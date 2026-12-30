<template>
  <template v-if="canUse">
    <!-- 右下角全局悬浮数字机器人入口 -->
    <a-tooltip :title="$t('ai.copilot.tooltip')" placement="left">
      <button type="button" class="copilot-fab" :class="{ active: copilotStore.open }" @click="copilotStore.toggle()">
        <a-badge :dot="hasActiveForm" :offset="[-2, 2]">
          <RobotOutlined class="fab-icon" />
        </a-badge>
      </button>
    </a-tooltip>

    <!-- 全局悬浮抽屉（不阻塞页面操作，切换路由时对话不销毁） -->
    <a-drawer
      v-model:open="copilotStore.open"
      placement="right"
      :width="drawerWidth"
      :mask="false"
      :body-style="{ padding: 0, display: 'flex', flexDirection: 'column', height: '100%' }"
      class="copilot-drawer"
    >
      <template #title>
        <div class="drawer-head">
          <RobotOutlined class="head-icon" />
          <div class="head-text">
            <div class="head-title">{{ $t('ai.copilot.title') }}</div>
            <div class="head-sub">{{ $t('ai.copilot.subtitle') }}</div>
          </div>
        </div>
      </template>
      <template #extra>
        <a-space :size="4">
          <a-dropdown v-if="conversations.length" placement="bottomRight" :trigger="['click']">
            <a-tooltip :title="$t('ai.copilot.history')">
              <a-button type="text" size="small">
                <template #icon><HistoryOutlined /></template>
              </a-button>
            </a-tooltip>
            <template #overlay>
              <a-menu :selected-keys="currentId ? [String(currentId)] : []" style="max-height: 280px; overflow: auto">
                <a-menu-item v-for="c in conversations" :key="String(c.id)" @click="selectConversation(c.id)">
                  {{ c.title || $t('ai.chat.untitled') }}
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
          <a-tooltip :title="$t('ai.chat.newChat')">
            <a-button type="text" size="small" :disabled="streaming" @click="newChat">
              <template #icon><PlusOutlined /></template>
            </a-button>
          </a-tooltip>
          <a-tooltip :title="$t('ai.copilot.openFullChat')">
            <a-button type="text" size="small" @click="openFullChat">
              <template #icon><ExpandOutlined /></template>
            </a-button>
          </a-tooltip>
        </a-space>
      </template>

      <!-- 当前页面与表单感知条 -->
      <div class="context-bar">
        <a-tag color="blue" :bordered="false" class="ctx-tag">
          {{ $t('ai.copilot.currentPage', { name: currentPageTitle }) }}
        </a-tag>
        <a-tag v-if="hasActiveForm" color="green" :bordered="false" class="ctx-tag">
          {{ $t('ai.copilot.formReady', { name: activeFormTitle }) }}
        </a-tag>
      </div>

      <!-- 未配置 / 未开启引导 -->
      <div v-if="status && !status.features?.CHAT" class="status-empty">
        <a-result
          :title="$t('ai.chat.notAvailable')"
          :sub-title="status.configured ? $t('ai.chat.disabledDesc') : $t('ai.chat.notConfiguredDesc')"
        >
          <template #icon><RobotOutlined style="color: var(--app-primary)" /></template>
          <template #extra>
            <a-button v-if="canConfig" type="primary" @click="goSettings">{{ $t('ai.chat.goSettings') }}</a-button>
            <span v-else class="sub-text">{{ $t('ai.chat.contactAdmin') }}</span>
          </template>
        </a-result>
      </div>

      <!-- 对话主体 -->
      <template v-else>
        <div ref="scrollRef" class="messages" @scroll="onScroll">
          <div v-if="!items.length && !loadingMessages" class="welcome">
            <RobotOutlined class="welcome-icon" />
            <h4>{{ $t('ai.copilot.welcome') }}</h4>
            <div class="sub-text">{{ $t('ai.copilot.welcomeDesc') }}</div>
            <div class="quick-list">
              <a-button v-for="q in quickPrompts" :key="q" class="quick-btn" @click="ask(q)">{{ q }}</a-button>
            </div>
          </div>
          <a-spin v-if="loadingMessages" class="loading" />
          <div v-for="item in items" :key="item.key" class="msg-row">
            <div v-if="item.kind === 'user'" class="user-row">
              <div class="user-bubble">{{ item.content }}</div>
            </div>
            <ChatTurn v-else :turn="item" @toggle-data="toggleData" @run-action="runAction" />
          </div>
        </div>

        <div class="composer">
          <div class="composer-box">
            <a-textarea
              v-model:value="input"
              :auto-size="{ minRows: 1, maxRows: 5 }"
              :placeholder="$t('ai.copilot.placeholder')"
              :maxlength="4000"
              :bordered="false"
              @keydown="onKeydown"
            />
            <a-button v-if="streaming" danger shape="round" size="small" @click="stop">
              <template #icon><PauseCircleOutlined /></template>{{ $t('ai.chat.stop') }}
            </a-button>
            <a-button v-else type="primary" shape="round" size="small" :disabled="!input.trim()" @click="ask(input)">
              <template #icon><SendOutlined /></template>{{ $t('ai.chat.send') }}
            </a-button>
          </div>
          <div class="disclaimer sub-text">{{ $t('ai.chat.disclaimer') }}</div>
        </div>
      </template>
    </a-drawer>
  </template>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  ExpandOutlined,
  HistoryOutlined,
  PauseCircleOutlined,
  PlusOutlined,
  RobotOutlined,
  SendOutlined
} from '@ant-design/icons-vue'
import { getAiStatus } from '@/api/ai/config'
import { createConversation, getToolData, listConversations, listMessages, sendMessage } from '@/api/ai/chat'
import { AiMessageRole } from '@/constants/enums'
import { useCopilotStore } from '@/store/copilot'
import { useUserStore } from '@/store/user'
import ChatTurn from '@/views/ai/chat/ChatTurn.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const copilotStore = useCopilotStore()
const userStore = useUserStore()

const canUse = computed(() => userStore.hasPerm('ai:chat:use'))
const canConfig = computed(() => userStore.hasPerm('ai:config:list'))
const drawerWidth = computed(() => (window.innerWidth < 520 ? '100vw' : 440))

const currentPageTitle = computed(() => route.meta?.title || route.path)
const hasActiveForm = computed(() => !!(copilotStore.activeForm && copilotStore.activeForm.route === route.path))
const activeFormTitle = computed(() => {
  const f = copilotStore.activeForm
  if (!f) return ''
  return typeof f.title === 'function' ? f.title() : f.title || f.key
})

const quickPrompts = computed(() => {
  const list = [t('ai.copilot.quickOnboard'), t('ai.copilot.quickNavigate')]
  if (hasActiveForm.value) list.push(t('ai.copilot.quickFill'))
  list.push(t('ai.copilot.quickData'))
  return list
})

const status = ref(null)
const conversations = ref([])
const currentId = ref(null)
const items = ref([])
const loadingMessages = ref(false)
const input = ref('')
const streaming = ref(false)
let controller = null
let initialized = false

function newTurn(key, streamingTurn = false) {
  return reactive({
    kind: 'assistant',
    key,
    content: '',
    steps: [],
    actions: [],
    streaming: streamingTurn,
    error: null,
    cancelled: false,
    tokens: null
  })
}

function buildItems(messages) {
  const out = []
  let turn = null
  for (const m of messages) {
    if (m.role === AiMessageRole.USER) {
      out.push({ kind: 'user', key: `m${m.id}`, content: m.content })
      turn = null
      continue
    }
    if (!turn) {
      turn = newTurn(`t${m.id}`)
      out.push(turn)
    }
    if (m.role === AiMessageRole.TOOL) {
      turn.steps.push(reactive({ key: `s${m.id}`, tool: m.toolName, label: m.toolLabel, arguments: m.content, messageId: m.id, open: false }))
    } else {
      if (m.content) turn.content += (turn.content ? '\n\n' : '') + m.content
      if (!m.hasToolCalls) turn.tokens = m.tokens
    }
  }
  return out
}

async function initOnOpen() {
  if (!canUse.value) return
  try {
    status.value = await getAiStatus()
    if (status.value?.features?.CHAT && !initialized) {
      initialized = true
      conversations.value = await listConversations()
    }
  } catch {
    // 全局拦截器已提示
  }
}

watch(
  () => copilotStore.open,
  (open) => {
    if (open) initOnOpen()
  }
)

async function selectConversation(id) {
  if (streaming.value || id === currentId.value) return
  currentId.value = id
  items.value = []
  loadingMessages.value = true
  try {
    items.value = buildItems(await listMessages(id))
    scrollToBottom(true)
  } finally {
    loadingMessages.value = false
  }
}

function newChat() {
  if (streaming.value) return
  currentId.value = null
  items.value = []
}

function openFullChat() {
  copilotStore.hide()
  router.push('/ai/chat')
}

function goSettings() {
  copilotStore.hide()
  router.push('/ai/settings')
}

async function toggleData(step) {
  step.open = !step.open
  if (!step.open || step.loaded) return
  step.loading = true
  try {
    const d = await getToolData(step.messageId)
    Object.assign(step, { data: d.data, total: d.total, truncated: d.truncated, error: d.error, loaded: true })
  } finally {
    step.loading = false
  }
}

function onKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
    e.preventDefault()
    if (!streaming.value && input.value.trim()) ask(input.value)
  }
}

async function ask(text) {
  const content = text.trim()
  if (!content || streaming.value) return
  streaming.value = true
  try {
    if (!currentId.value) {
      const c = await createConversation()
      currentId.value = c.id
    }
    input.value = ''
    items.value.push({ kind: 'user', key: `u${Date.now()}`, content })
    const turn = newTurn(`a${Date.now()}`, true)
    items.value.push(turn)
    scrollToBottom(true)
    controller = new AbortController()
    try {
      await sendMessage(
        currentId.value,
        content,
        { onEvent: (name, data) => onEvent(turn, name, data) },
        controller.signal,
        copilotStore.buildPageContext(route)
      )
    } catch {
      if (!turn.content && !turn.steps.length) items.value.splice(items.value.length - 2, 2)
      input.value = input.value || content
    }
    if (controller?.signal.aborted) turn.cancelled = true
    turn.streaming = false
    turn.steps.forEach((s) => (s.running = false))
    conversations.value = await listConversations().catch(() => conversations.value)
  } finally {
    streaming.value = false
    controller = null
  }
}

function onEvent(turn, name, data) {
  if (name === 'delta') {
    turn.content += data.text
  } else if (name === 'status') {
    turn.steps.push(reactive({ key: `s${turn.steps.length}`, tool: data.tool, status: data.text, running: true, open: false }))
  } else if (name === 'data') {
    const step = [...turn.steps].reverse().find((s) => s.running && s.tool === data.tool)
    const fields = {
      label: data.label,
      arguments: data.arguments,
      messageId: data.messageId,
      data: data.data,
      total: data.total,
      truncated: data.truncated,
      error: data.error,
      running: false,
      loaded: true,
      open: false
    }
    if (step) Object.assign(step, fields)
    else turn.steps.push(reactive({ key: `s${turn.steps.length}`, tool: data.tool, ...fields }))
  } else if (name === 'action') {
    const act = reactive({ ...data, executed: false })
    turn.actions.push(act)
    if (act.auto) {
      copilotStore.executeAction(act, router).then((ok) => {
        if (ok) act.executed = true
      })
    }
  } else if (name === 'done') {
    turn.tokens = (data.usage?.promptTokens || 0) + (data.usage?.completionTokens || 0)
    turn.estimated = data.usage?.estimated
    turn.cancelled = data.cancelled
  } else if (name === 'error') {
    turn.error = data.message
  }
  scrollToBottom()
}

async function runAction(act) {
  const ok = await copilotStore.executeAction(act, router)
  if (ok) act.executed = true
}

function stop() {
  controller?.abort()
}

const scrollRef = ref()
let stick = true
function onScroll() {
  const el = scrollRef.value
  if (el) stick = el.scrollHeight - el.scrollTop - el.clientHeight < 80
}
function scrollToBottom(force = false) {
  if (!force && !stick) return
  nextTick(() => {
    const el = scrollRef.value
    if (el) el.scrollTop = el.scrollHeight
    stick = true
  })
}

function onGlobalKeydown(e) {
  if (!canUse.value) return
  if (e.altKey && !e.ctrlKey && !e.metaKey && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    copilotStore.toggle()
  }
}

onMounted(() => window.addEventListener('keydown', onGlobalKeydown))
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onGlobalKeydown)
  controller?.abort()
})
</script>

<style scoped>
.copilot-fab {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 900;
  width: 48px;
  height: 48px;
  border-radius: 50%;
  border: none;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--app-primary);
  color: #fff;
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.2);
  transition: transform 0.2s, box-shadow 0.2s;
}
.copilot-fab:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.26);
}
.copilot-fab.active {
  opacity: 0.85;
}
.fab-icon {
  font-size: 22px;
  color: #fff;
}
.drawer-head {
  display: flex;
  align-items: center;
  gap: 10px;
}
.head-icon {
  font-size: 22px;
  color: var(--app-primary);
}
.head-title {
  font-size: 15px;
  font-weight: 600;
  line-height: 1.2;
}
.head-sub {
  font-size: 11px;
  color: var(--app-text-3);
  font-weight: 400;
  margin-top: 2px;
}
.context-bar {
  flex: none;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 8px 14px;
  border-bottom: 1px solid var(--app-border);
  background: var(--app-hover);
}
.ctx-tag {
  margin: 0;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}
.status-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
}
.messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.welcome {
  text-align: center;
  padding: 20px 8px;
}
.welcome-icon {
  font-size: 36px;
  color: var(--app-primary);
  margin-bottom: 8px;
}
.welcome h4 {
  margin: 0 0 6px;
  font-size: 16px;
}
.quick-list {
  margin-top: 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.quick-btn {
  height: auto;
  white-space: normal;
  text-align: left;
  padding: 8px 12px;
  line-height: 1.45;
}
.loading {
  margin: 24px auto;
}
.user-row {
  display: flex;
  justify-content: flex-end;
}
.user-bubble {
  max-width: 85%;
  padding: 8px 12px;
  border-radius: 12px 12px 2px 12px;
  background: var(--app-primary);
  color: #fff;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 13px;
}
.composer {
  flex: none;
  padding: 10px 14px 12px;
  border-top: 1px solid var(--app-border);
  background: var(--app-surface);
}
.composer-box {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  padding: 6px 8px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
}
.disclaimer {
  margin-top: 6px;
  font-size: 11px;
  text-align: center;
}
.sub-text {
  color: var(--app-text-3);
  font-size: 12px;
}
</style>
