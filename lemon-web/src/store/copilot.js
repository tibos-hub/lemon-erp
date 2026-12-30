import { defineStore } from 'pinia'
import { message } from 'ant-design-vue'
import { t } from '@/locales'
import { setPendingPrefill } from '@/composables/useAiPrefill'

/**
 * 全局数字机器人（AI Copilot）状态管理：
 * - 控制全局悬浮抽屉开关
 * - 维护当前页面通过 useCopilotForm 注册的活跃表单元数据与回填方法
 * - 负责执行后端 SSE action 指令（自动跳页、跳页/原地预填单据、直接填写当前表单）
 */
export const useCopilotStore = defineStore('copilot', {
  state: () => ({
    open: false,
    /** 当前页面注册的表单：{ key, route, title, fields, values, isOpen, apply } */
    activeForm: null,
    /** 当前已在目标页时触发的即时预填广播：{ form, result, seq } */
    livePrefill: null
  }),
  actions: {
    show() {
      this.open = true
    },
    hide() {
      this.open = false
    },
    toggle() {
      this.open = !this.open
    },
    registerForm(entry) {
      this.activeForm = entry
    },
    unregisterForm(key) {
      if (this.activeForm?.key === key) {
        this.activeForm = null
      }
    },
    clearLivePrefill(seq) {
      if (!seq || this.livePrefill?.seq === seq) {
        this.livePrefill = null
      }
    },
    /** 构造发送给后端的当前页面上下文（仅携带当前路由匹配的表单） */
    buildPageContext(route) {
      if (!route) return null
      const ctx = {
        route: route.path,
        title: route.meta?.title || '',
        form: null
      }
      const f = this.activeForm
      if (f && f.route === route.path) {
        const fields = typeof f.fields === 'function' ? f.fields() : f.fields
        const values = typeof f.values === 'function' ? f.values() : f.values
        const open = typeof f.isOpen === 'function' ? !!f.isOpen() : !!f.isOpen
        const title = typeof f.title === 'function' ? f.title() : f.title
        if (Array.isArray(fields) && fields.length) {
          ctx.form = {
            key: f.key,
            title: title || f.key,
            open,
            fields,
            values: values || {}
          }
        }
      }
      return ctx
    },
    /**
     * 执行数字机器人下发的界面动作指令
     * @returns {Promise<boolean>} 是否已成功执行
     */
    async executeAction(action, router) {
      if (!action || !action.type) return false
      if (action.type === 'NAVIGATE' && action.path) {
        await router.push({ path: action.path, query: action.query || undefined })
        return true
      }
      if (action.type === 'OPEN_CREATE_PREFILL' && action.path && action.payload) {
        const payload = action.payload
        const formKey = action.form || payload.form
        if (router.currentRoute.value.path === action.path) {
          this.livePrefill = { form: formKey, result: payload, seq: Date.now() }
        } else {
          setPendingPrefill(payload)
          await router.push({ path: action.path, query: { ai: formKey } })
        }
        return true
      }
      if (action.type === 'FILL_CURRENT_FORM') {
        const f = this.activeForm
        const payload = action.payload || {}
        const fields = payload.fields || {}
        const notes = payload.notes || []
        if (!f || (action.form && f.key !== action.form)) {
          if (action.path && router.currentRoute.value.path !== action.path) {
            await router.push(action.path)
          }
          message.warning(t('ai.copilot.formNotReady'))
          return false
        }
        await f.apply(fields, notes)
        message.success(t('ai.copilot.formFilled'))
        return true
      }
      return false
    }
  }
})
