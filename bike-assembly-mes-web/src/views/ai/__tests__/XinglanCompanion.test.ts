import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createApp, defineComponent, h, nextTick, type App } from 'vue'
import XinglanCompanion from '../XinglanCompanion.vue'

vi.mock('../XinglanArt.vue', () => ({ default: defineComponent({ template: '<span />' }) }))
vi.mock('@element-plus/icons-vue', () => ({
  ArrowRight: defineComponent({ template: '<i />' }),
  Close: defineComponent({ template: '<i />' }),
}))

let app: App
let host: HTMLDivElement
const flush = async () => { await nextTick(); await Promise.resolve(); await nextTick() }

function mountCompanion() {
  host = document.createElement('div')
  document.body.append(host)
  app = createApp(defineComponent({
    setup: () => () => h(XinglanCompanion, {
      welcome: false,
      busy: false,
      outcome: 'idle',
      drawerOpen: false,
      suggestions: ['查看工单'],
    }),
  }))
  app.component('el-icon', defineComponent({ setup: (_, { slots }) => () => h('i', slots.default?.()) }))
  app.mount(host)
  return flush().then(() => host.querySelector<HTMLElement>('.xinglan-dock')!)
}

function pointerEvent(type: string, x: number, y: number, pointerId = 1) {
  const event = new Event(type, { bubbles: true })
  Object.defineProperties(event, {
    button: { value: 0 }, pointerId: { value: pointerId }, clientX: { value: x }, clientY: { value: y },
  })
  return event
}

beforeEach(() => {
  localStorage.clear()
  localStorage.setItem('mes.xinglan.collapsed.v1', 'false')
  vi.stubGlobal('innerWidth', 320)
  vi.stubGlobal('innerHeight', 700)
})
afterEach(() => {
  app?.unmount()
  host?.remove()
  vi.unstubAllGlobals()
})

describe('XinglanCompanion interactions', () => {
  it('starts quietly and remembers explicit expansion and collapse', async () => {
    localStorage.removeItem('mes.xinglan.collapsed.v1')
    await mountCompanion()
    expect(host.querySelector('.xinglan-dock')).toBeNull()
    host.querySelector<HTMLButtonElement>('.xinglan-entry')!.click()
    await flush()
    expect(host.querySelector('.xinglan-dock')).not.toBeNull()
    expect(localStorage.getItem('mes.xinglan.collapsed.v1')).toBe('false')
    host.querySelector<HTMLButtonElement>('.dock-hide')!.click()
    await flush()
    expect(host.querySelector('.xinglan-dock')).toBeNull()
    expect(localStorage.getItem('mes.xinglan.collapsed.v1')).toBe('true')
  })

  it('opens the assistant card and gives a visible greeting reaction on click', async () => {
    const dock = await mountCompanion()
    const button = dock.querySelector<HTMLButtonElement>('.mascot-button')!

    button.click()
    await flush()

    expect(host.querySelector('.xinglan-card')).not.toBeNull()
    expect(button.classList.contains('is-greeting')).toBe(true)
  })

  it('drags within the viewport, persists its position, and does not toggle the card', async () => {
    const dock = await mountCompanion()
    const button = dock.querySelector<HTMLButtonElement>('.mascot-button')!
    vi.spyOn(dock, 'getBoundingClientRect').mockReturnValue({
      x: 240, y: 560, left: 240, top: 560, right: 340, bottom: 680, width: 100, height: 120,
      toJSON: () => ({}),
    })

    button.dispatchEvent(pointerEvent('pointerdown', 260, 580))
    document.dispatchEvent(pointerEvent('pointermove', 700, 900))
    await flush()
    document.dispatchEvent(pointerEvent('pointerup', 700, 900))
    button.click()
    await flush()

    expect(dock.style.left).toBe('220px')
    expect(dock.style.top).toBe('580px')
    expect(JSON.parse(localStorage.getItem('mes.xinglan.position.v1') || 'null')).toEqual({ left: 220, top: 580 })
    expect(host.querySelector('.xinglan-card')).toBeNull()
  })

  it('restores a saved position and reclamps it after the viewport shrinks', async () => {
    localStorage.setItem('mes.xinglan.position.v1', JSON.stringify({ left: 800, top: 800 }))
    const dock = await mountCompanion()
    vi.spyOn(dock, 'getBoundingClientRect').mockReturnValue({
      x: 0, y: 0, left: 0, top: 0, right: 100, bottom: 120, width: 100, height: 120,
      toJSON: () => ({}),
    })
    window.dispatchEvent(new Event('resize'))
    await flush()

    expect(dock.style.left).toBe('220px')
    expect(dock.style.top).toBe('580px')
  })
})
