import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createApp, ref, type App } from 'vue'
import { useAiWorkbenchTheme } from '../useAiTheme'

let app: App | undefined
let host: HTMLDivElement
const active = ref(true)
function mount() {
  let state!: ReturnType<typeof useAiWorkbenchTheme>
  host = document.createElement('div')
  app = createApp({ setup() { state = useAiWorkbenchTheme(active); return () => null } })
  app.mount(host)
  return state
}
beforeEach(() => { localStorage.clear(); active.value = true })
afterEach(() => { app?.unmount(); host?.remove(); vi.restoreAllMocks() })

describe('AI workbench theme lifecycle', () => {
  it('starts light and persists both directions', () => {
    const state = mount()
    expect(state.isDark.value).toBe(false)
    state.toggleTheme()
    expect(document.documentElement.classList.contains('ai-workbench-dark')).toBe(true)
    expect(localStorage.getItem('mes.ai.theme.v1')).toBe('dark')
    state.toggleTheme()
    expect(document.documentElement.classList.contains('ai-workbench-dark')).toBe(false)
    expect(localStorage.getItem('mes.ai.theme.v1')).toBe('light')
  })
  it('restores preference and removes document theme on business routes and unmount', () => {
    localStorage.setItem('mes.ai.theme.v1', 'dark')
    const state = mount()
    expect(state.isDark.value).toBe(true)
    expect(state.isAppliedDark.value).toBe(true)
    active.value = false
    expect(document.documentElement.classList.contains('ai-workbench-dark')).toBe(false)
    expect(state.isAppliedDark.value).toBe(false)
    active.value = true
    expect(document.documentElement.classList.contains('ai-workbench-dark')).toBe(true)
    app!.unmount(); app = undefined
    expect(document.documentElement.classList.contains('ai-workbench-dark')).toBe(false)
    expect(localStorage.getItem('mes.ai.theme.v1')).toBe('dark')
  })
  it('ignores invalid saved values', () => {
    localStorage.setItem('mes.ai.theme.v1', 'unexpected')
    expect(mount().isDark.value).toBe(false)
  })
  it('still toggles when browser storage is unavailable', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('blocked') })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('blocked') })
    const state = mount()
    expect(() => state.toggleTheme()).not.toThrow()
    expect(state.isDark.value).toBe(true)
  })
  it('synchronizes preference changes from another tab', () => {
    const state = mount()
    localStorage.setItem('mes.ai.theme.v1', 'dark')
    window.dispatchEvent(new StorageEvent('storage', { key: 'mes.ai.theme.v1', storageArea: localStorage }))
    expect(state.isDark.value).toBe(true)
    localStorage.clear()
    window.dispatchEvent(new StorageEvent('storage', { key: null, storageArea: localStorage }))
    expect(state.isDark.value).toBe(false)
  })
})
