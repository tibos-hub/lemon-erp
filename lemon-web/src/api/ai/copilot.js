import request from '@/utils/request'

/** 数字机器人：当前页面自然语言通用填表 */
export const fillCurrentForm = (instruction, form) =>
  request.post('/ai/copilot/fill-form', { instruction, form }, { timeout: 120000 })

/** 数字机器人：已加载的软件知识库与单据预填目标 */
export const getCopilotCapabilities = () => request.get('/ai/copilot/capabilities')
