import { onBeforeUnmount, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useCopilotStore } from '@/store/copilot'

/**
 * 将当前页面的表单注册到全局数字机器人，使用户在任意页面即可通过自然语言让 AI 自动填表。
 *
 * @param {object} options
 * @param {string} options.key                表单唯一标识（如 'wms-warehouse'）
 * @param {string|Function} options.title     表单名称
 * @param {Array|Function} options.fields     可填字段定义：[{ name, label, type, required, description, options }]
 * @param {object|Function} [options.values]  当前表单值快照
 * @param {boolean|Function} [options.isOpen] 表单抽屉是否已打开
 * @param {Function} options.apply            (fields, notes) => Promise | void，打开表单并将字段写入响应式对象
 */
export function useCopilotForm(options) {
  const route = useRoute()
  const copilotStore = useCopilotStore()

  onMounted(() => {
    copilotStore.registerForm({
      key: options.key,
      route: route.path,
      title: options.title,
      fields: options.fields,
      values: options.values,
      isOpen: options.isOpen,
      apply: options.apply
    })
  })

  onBeforeUnmount(() => {
    copilotStore.unregisterForm(options.key)
  })
}
