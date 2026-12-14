import { afterEach, describe, expect, it, vi } from 'vitest'
import { createApp, h, nextTick } from 'vue'
import type { AiTask } from '@/api/aiTasks'
import AiTaskList from '../AiTaskList.vue'

const task = (status: string): AiTask => ({
  taskId: 'task-1', title: '质量异常分析', conversationId: 12, retrievalMode: 'FUSED', provider: 'LOCAL',
  taskType: 'ANALYSIS', status, createdAt: '2026-11-26T10:00:00', updatedAt: '2026-11-26T10:00:00'
})

describe('task list context menu', () => {
  let app: ReturnType<typeof createApp> | undefined
  let host: HTMLDivElement | undefined

  function mount(status: string, onAction = vi.fn()) {
    host = document.createElement('div')
    document.body.append(host)
    app = createApp({ render: () => h(AiTaskList, { tasks: [task(status)], onAction }) })
    app.mount(host)
    return { onAction }
  }

  afterEach(() => {
    app?.unmount(); app = undefined
    host?.remove(); host = undefined
    document.body.querySelectorAll('.task-menu-layer').forEach(element => element.remove())
  })

  it('opens on right click and exposes cancellation only for active tasks', async () => {
    const { onAction } = mount('RUNNING')
    host!.querySelector('tbody tr')!.dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, clientX: 20, clientY: 20 }))
    await nextTick()
    const menu = document.body.querySelector('[role="menu"]')!
    expect(menu.textContent).toContain('取消任务')
    expect(menu.textContent).not.toContain('重试任务')
    ;[...menu.querySelectorAll('button')].find(button => button.textContent === '取消任务')!.click()
    expect(onAction).toHaveBeenCalledWith('cancel', expect.objectContaining({ taskId: 'task-1' }))
  })

  it('omits cancellation for completed tasks and opens by the keyboard context-menu key', async () => {
    mount('COMPLETED')
    const button = host!.querySelector<HTMLButtonElement>('.task-action-button')!
    button.dispatchEvent(new KeyboardEvent('keydown', { key: 'ContextMenu', bubbles: true }))
    await nextTick()
    const menu = document.body.querySelector('[role="menu"]')!
    expect(menu.textContent).not.toContain('取消任务')
    expect(menu.textContent).not.toContain('重试任务')
    expect(menu.textContent).toContain('复制任务问题')
  })
})
