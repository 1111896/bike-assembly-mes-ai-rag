import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createApp, nextTick, type App } from 'vue'
import AiWorkbench from '../AiWorkbench.vue'
import type { AiConversation, AiConversationMessage } from '@/api/ai'

const api = vi.hoisted(() => ({
  createAiConversation: vi.fn(), getAiConversation: vi.fn(), streamAiConversation: vi.fn(),
  listAiConversations: vi.fn(), listAiWorkflows: vi.fn(), listAiKnowledgeFiles: vi.fn(),
  deleteAiConversation: vi.fn(), deleteAiKnowledgeFile: vi.fn(), downloadAiKnowledgeFile: vi.fn(),
  publishAiWorkflow: vi.fn(), renameAiConversation: vi.fn(), replaceAiKnowledgeFile: vi.fn(),
  restoreAiWorkflow: vi.fn(), saveAiWorkflowDraft: vi.fn(), uploadAiKnowledgeFile: vi.fn(), validateAiWorkflow: vi.fn(),
}))
const user = vi.hoisted(() => ({ permissions: ['admin:ai:view'] as string[] }))
vi.mock('@/api/ai', () => api)
vi.mock('@/stores/user', () => ({ useUserStore: () => user }))
vi.mock('element-plus', () => ({ ElMessage: { error: vi.fn(), warning: vi.fn(), success: vi.fn() }, ElMessageBox: {} }))

interface State {
  current: AiConversation | null
  messages: AiConversationMessage[]
  draftQuestion: string
  selectedMode: 'RAG' | 'GRAPHRAG' | 'FUSED'
  provider: 'LOCAL' | 'CLOUD'
  creating: boolean
  sending: boolean
  openingConversation: boolean
  historyError: string
  filesError: string
  suggestions: string[]
  sendMessage(): Promise<void>
  openConversation(id: number): Promise<void>
  newChat(): void
  refreshConversations(): Promise<void>
  refreshFiles(): Promise<void>
  handleComposerKey(event: KeyboardEvent): void
}
let app: App
let state: State
let host: HTMLDivElement
const conversation = (id: number): AiConversation => ({ conversationId: id, title: '测试对话', retrievalMode: 'RAG', workflowVersionId: 1, messages: [] })
const flush = async () => { await Promise.resolve(); await nextTick(); await Promise.resolve() }

beforeEach(async () => {
  vi.resetAllMocks()
  user.permissions = ['admin:ai:view']
  api.listAiConversations.mockResolvedValue([])
  api.listAiWorkflows.mockResolvedValue([])
  api.listAiKnowledgeFiles.mockResolvedValue([])
  api.createAiConversation.mockResolvedValue(conversation(1))
  api.getAiConversation.mockResolvedValue(conversation(1))
  api.streamAiConversation.mockResolvedValue(undefined)
  host = document.createElement('div')
  app = createApp({ ...AiWorkbench, render: () => null })
  const instance = app.mount(host)
  state = (instance.$ as unknown as { setupState: State }).setupState
  await flush()
})
afterEach(() => { app.unmount(); host.remove() })

describe('conversation-first composer', () => {
  it('filters suggestions by permissions and gives admins the supported set', async () => {
    expect(state.suggestions).toEqual(['MES 系统里的工序和工单有什么区别？'])
    app.unmount()
    user.permissions = ['*:*:*']
    app = createApp({ ...AiWorkbench, render: () => null })
    const instance = app.mount(host)
    state = (instance.$ as unknown as { setupState: State }).setupState
    await flush()
    expect(state.suggestions).toHaveLength(3)
  })

  it('creates the selected agent on first send and preserves its question and provider', async () => {
    state.selectedMode = 'FUSED'
    state.provider = 'CLOUD'
    state.draftQuestion = '  分析最近的质量异常  '
    await state.sendMessage()
    expect(api.createAiConversation).toHaveBeenCalledWith('FUSED')
    expect(api.streamAiConversation).toHaveBeenCalledWith(1, expect.objectContaining({question: '分析最近的质量异常', provider: 'CLOUD'}), expect.any(String), expect.any(Function))
    expect(state.draftQuestion).toBe('')
    expect(state.sending).toBe(false)
  })

  it('ignores repeated sends while the first conversation is being created', async () => {
    let resolve!: (value: AiConversation) => void
    api.createAiConversation.mockReturnValueOnce(new Promise<AiConversation>(done => { resolve = done }))
    state.draftQuestion = '库存预警情况如何？'
    const pending = state.sendMessage()
    expect(state.creating).toBe(true)
    await state.sendMessage()
    expect(api.createAiConversation).toHaveBeenCalledTimes(1)
    resolve(conversation(1))
    await pending
    expect(api.streamAiConversation).toHaveBeenCalledTimes(1)
  })

  it('retains the draft after creation fails so it can be retried', async () => {
    api.createAiConversation.mockRejectedValueOnce(new Error('服务不可用'))
    state.draftQuestion = '返工后为什么再次质检？'
    await state.sendMessage()
    expect(state.draftQuestion).toBe('返工后为什么再次质检？')
    expect(state.creating).toBe(false)
    expect(api.streamAiConversation).not.toHaveBeenCalled()
    await state.sendMessage()
    expect(api.streamAiConversation).toHaveBeenCalledTimes(1)
  })

  it('ignores IME confirmation and Shift+Enter, and submits plain Enter', async () => {
    state.draftQuestion = '返工后质检'
    for (const options of [{isComposing: true}, {keyCode: 229}, {shiftKey: true}]) {
      const event = new KeyboardEvent('keydown', {key: 'Enter', cancelable: true, ...options})
      state.handleComposerKey(event)
      expect(event.defaultPrevented).toBe(false)
    }
    expect(api.createAiConversation).not.toHaveBeenCalled()
    const enter = new KeyboardEvent('keydown', {key: 'Enter', cancelable: true})
    state.handleComposerKey(enter)
    expect(enter.defaultPrevented).toBe(true)
    await vi.waitFor(() => expect(api.streamAiConversation).toHaveBeenCalledTimes(1))
    await vi.waitFor(() => expect(state.sending).toBe(false))
  })

  it('does not let a delayed history request overwrite a new chat', async () => {
    let resolve!: (value: AiConversation) => void
    api.getAiConversation.mockReturnValueOnce(new Promise<AiConversation>(done => { resolve = done }))
    const opening = state.openConversation(7)
    await vi.waitFor(() => expect(api.getAiConversation).toHaveBeenCalledWith(7))
    state.newChat()
    state.draftQuestion = '新问题'
    resolve(conversation(7))
    await opening
    expect(state.current).toBeNull()
    expect(state.draftQuestion).toBe('新问题')
    expect(state.openingConversation).toBe(false)
  })

  it('keeps the newest conversation selection when responses arrive out of order', async () => {
    let resolve!: (value: AiConversation) => void
    api.getAiConversation.mockReturnValueOnce(new Promise<AiConversation>(done => { resolve = done })).mockResolvedValueOnce(conversation(8))
    const oldRequest = state.openConversation(7)
    await vi.waitFor(() => expect(api.getAiConversation).toHaveBeenCalledWith(7))
    await state.openConversation(8)
    resolve(conversation(7))
    await oldRequest
    expect(state.current?.conversationId).toBe(8)
  })

  it('shows failed history and file loads separately from empty results, and clears errors on retry', async () => {
    api.listAiConversations.mockRejectedValueOnce(new Error('offline'))
    api.listAiKnowledgeFiles.mockRejectedValueOnce(new Error('offline'))
    await Promise.all([state.refreshConversations(), state.refreshFiles()])
    expect(state.historyError).toContain('重试')
    expect(state.filesError).toContain('重试')
    await Promise.all([state.refreshConversations(), state.refreshFiles()])
    expect(state.historyError).toBe('')
    expect(state.filesError).toBe('')
  })
})
