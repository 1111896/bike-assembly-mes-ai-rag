import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createApp, nextTick, type App } from 'vue'
import AiWorkspacePanel from '../AiWorkspacePanel.vue'
import TaskReport from '../TaskReport.vue'
import type { AiTask, CreateTask, TaskAction } from '@/api/aiTasks'

const mocks = vi.hoisted(() => ({
  listTasks: vi.fn(), listWorkspaces: vi.fn(), getTask: vi.fn(), createTask: vi.fn(), retryTask: vi.fn(), cancelTask: vi.fn(),
  watchTask: vi.fn(), listActions: vi.fn(), previewAction: vi.fn(), confirmAction: vi.fn(), saveWorkspace: vi.fn(), permissions: ['admin:ai:view'],
}))
vi.mock('@/api/aiTasks', async importOriginal => ({ ...await importOriginal<typeof import('@/api/aiTasks')>(), ...mocks }))
vi.mock('@/stores/user', () => ({ useUserStore: () => ({ permissions: mocks.permissions }) }))
vi.mock('element-plus', () => ({ ElMessage: { error: vi.fn(), warning: vi.fn(), success: vi.fn() } }))

const task = (id: string, status = 'COMPLETED', workspaceId?: number): AiTask => ({ taskId: id, title: `质量分析 ${id}`, conversationId: Number(id), retrievalMode: 'FUSED', provider: 'LOCAL', taskType: 'ANALYSIS', status, workspaceId, createdAt: '2026-11-26T10:00:00', updatedAt: '2026-11-26T10:00:00' })
const flush = async () => { await Promise.resolve(); await nextTick(); await Promise.resolve() }
interface State {
  tasks: AiTask[]; selected: AiTask | null; filtered: AiTask[]; search: string; filter: string; workspaceId?: number
  form: CreateTask; submitting: boolean; submitError: string; composerOpen: boolean; error: string; contextError: string; detailError: string
  acknowledged: Record<string, boolean>; actionOptions: { value: string }[]; busy: boolean
  reload(): Promise<void>; submitTask(): Promise<void>; selectTask(id: string): Promise<void>; closeDetail(): void
  stopTask(): Promise<void>; retrySelected(): Promise<void>; approve(action: TaskAction): Promise<void>
}
let app: App, host: HTMLDivElement, state: State
beforeEach(async () => {
  vi.clearAllMocks(); mocks.permissions = ['admin:ai:view']
  mocks.listTasks.mockResolvedValue([]); mocks.listWorkspaces.mockResolvedValue([]); mocks.listActions.mockResolvedValue([])
  mocks.watchTask.mockImplementation(() => new Promise(() => {}))
  host = document.createElement('div')
  app = createApp({ ...AiWorkspacePanel, render: () => null }, { active: true, view: 'workspace' })
  state = (app.mount(host).$ as unknown as { setupState: State }).setupState
  await flush()
})
afterEach(() => { app.unmount(); host.remove(); vi.useRealTimers() })

describe('persistent workspace interactions', () => {
  it('combines title, state and workspace filters', async () => {
    mocks.listTasks.mockResolvedValue([task('1', 'RUNNING', 7), task('2', 'COMPLETED', 7), task('3', 'FAILED', 8)])
    await state.reload(); state.workspaceId = 7; state.filter = 'ACTIVE'
    expect(state.filtered.map(t => t.taskId)).toEqual(['1'])
    state.filter = 'ALL'; state.search = '2'; expect(state.filtered.map(t => t.taskId)).toEqual(['2'])
    state.workspaceId = undefined; state.search = ''; state.filter = 'ISSUES'; expect(state.filtered.map(t => t.taskId)).toEqual(['3'])
  })
  it('retains draft and submission key after network failure and prevents double submit', async () => {
    state.form.question = '  最近质量异常  '
    mocks.createTask.mockRejectedValueOnce(new Error('network')).mockResolvedValueOnce(task('1', 'QUEUED'))
    mocks.getTask.mockResolvedValue(task('1', 'QUEUED'))
    await state.submitTask(); expect(state.form.question).toBe('  最近质量异常  '); expect(state.submitError).toBeTruthy()
    const firstKey = mocks.createTask.mock.calls[0][1]
    await state.submitTask(); expect(mocks.createTask.mock.calls[1][1]).toBe(firstKey); expect(state.form.question).toBe('')
    expect(state.selected?.taskId).toBe('1')
  })
  it('ignores repeated submissions until the first returns', async () => {
    let done!: (task: AiTask) => void; mocks.createTask.mockReturnValueOnce(new Promise<AiTask>(resolve => { done = resolve }))
    mocks.getTask.mockResolvedValue(task('1')); state.form.question = '分析质量'
    const pending = state.submitTask(); await state.submitTask(); expect(mocks.createTask).toHaveBeenCalledTimes(1)
    done(task('1')); await pending; expect(state.submitting).toBe(false)
  })
  it('automatically uses local analysis for private context', async () => {
    mocks.listWorkspaces.mockResolvedValue([{ workspaceId: 7, name: '私有', context: '内部数据', updatedAt: '' }]); await state.reload()
    state.form.provider = 'CLOUD'; state.form.taskType = 'PLAN'; state.form.workspaceId = 7; await nextTick()
    expect(state.form.provider).toBe('LOCAL'); expect(state.form.taskType).toBe('ANALYSIS')
  })
  it('keeps newest selection when detail requests complete out of order', async () => {
    let first!: (task: AiTask) => void; mocks.getTask.mockReturnValueOnce(new Promise<AiTask>(resolve => { first = resolve })).mockResolvedValueOnce(task('2'))
    const pending = state.selectTask('1'); await state.selectTask('2'); first(task('1')); await pending
    expect(state.selected?.taskId).toBe('2')
  })
  it('aborts live updates on close and ignores delayed snapshots', async () => {
    let callback!: (task: AiTask) => void, signal!: AbortSignal
    mocks.getTask.mockResolvedValue(task('1', 'RUNNING'))
    mocks.watchTask.mockImplementation((_id, abortSignal, onSnapshot) => { signal = abortSignal; callback = onSnapshot; return new Promise(() => {}) })
    await state.selectTask('1'); state.closeDetail(); expect(signal.aborted).toBe(true)
    callback(task('1')); expect(state.selected).toBeNull()
  })
  it('persists cancellation state and creates a new retry task', async () => {
    mocks.getTask.mockResolvedValueOnce(task('1', 'RUNNING')).mockResolvedValueOnce(task('2', 'QUEUED'))
    mocks.cancelTask.mockResolvedValue(task('1', 'CANCELLED')); mocks.retryTask.mockResolvedValue(task('2', 'QUEUED'))
    await state.selectTask('1'); await state.stopTask(); expect(state.selected?.status).toBe('CANCELLED')
    await state.retrySelected(); expect(state.selected?.taskId).toBe('2'); expect(mocks.retryTask).toHaveBeenCalledWith('1', expect.any(String))
  })
  it('requires explicit acknowledgement for each approval', async () => {
    mocks.getTask.mockResolvedValue(task('1')); await state.selectTask('1')
    const action = { actionId: 'approval-1', operation: 'WORK_ORDER_PAUSE', status: 'PENDING_CONFIRMATION', target: 'WO-1', impact: '暂停', reason: '质量问题' }
    await state.approve(action); expect(mocks.confirmAction).not.toHaveBeenCalled()
    state.acknowledged[action.actionId] = true; await state.approve(action)
    expect(mocks.confirmAction).toHaveBeenCalledWith('1', 'approval-1')
    expect(state.actionOptions).toEqual([])
  })
  it('exposes an error state when loading fails instead of creating demonstration tasks', async () => {
    mocks.listTasks.mockRejectedValue(new Error('unavailable')); await state.reload()
    expect(state.error).toBeTruthy(); expect(state.tasks).toEqual([])
  })
  it('keeps usable tasks when only business context fails and clears that error on retry', async () => {
    mocks.listTasks.mockResolvedValue([task('1')]); mocks.listWorkspaces.mockRejectedValueOnce(new Error('context offline'))
    await state.reload()
    expect(state.tasks.map(t => t.taskId)).toEqual(['1']); expect(state.error).toBe(''); expect(state.contextError).toBeTruthy()
    await state.reload(); expect(state.contextError).toBe('')
  })
  it('retains loaded tasks and search when returning from a report or refresh fails', async () => {
    mocks.listTasks.mockResolvedValue([task('1'), task('2')]); await state.reload()
    state.search = '1'; state.filter = 'DONE'; mocks.getTask.mockResolvedValue(task('1'))
    await state.selectTask('1'); state.closeDetail()
    expect(state.search).toBe('1'); expect(state.filter).toBe('DONE'); expect(state.filtered.map(t => t.taskId)).toEqual(['1'])
    mocks.listTasks.mockRejectedValueOnce(new Error('offline')); await state.reload()
    expect(state.tasks).toHaveLength(2); expect(state.error).toBeTruthy(); expect(state.contextError).toBe('')
  })
  it('renders untrusted report HTML as inert text', () => {
    app.unmount(); app = createApp(TaskReport, { content: '# 质量报告\n\n<img src=x onerror=alert(1)>\n<script>alert(1)</script>\n\n- 需核查工单' }); app.mount(host)
    expect(host.querySelector('h2')?.textContent).toBe('质量报告')
    expect(host.querySelector('img')).toBeNull(); expect(host.querySelector('script')).toBeNull()
    expect(host.textContent).toContain('<script>alert(1)</script>'); expect(host.querySelectorAll('li')).toHaveLength(1)
  })
})
