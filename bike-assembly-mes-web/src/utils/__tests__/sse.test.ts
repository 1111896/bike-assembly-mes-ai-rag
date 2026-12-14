import { describe, expect, it } from 'vitest'
import { consumeSse } from '../sse'

describe('SSE decoder', () => {
  it('preserves Chinese UTF-8 across byte boundaries and handles CRLF and multiple frames', async () => {
    const text = 'event: delta\r\ndata: {"text":"工单质检"}\r\n\r\n: heartbeat\n\nevent: completed\ndata: {"status":"COMPLETED"}\n\n'
    const bytes = new TextEncoder().encode(text)
    const body = new ReadableStream({ start(controller) { for (const byte of bytes) controller.enqueue(new Uint8Array([byte])); controller.close() } })
    const events: unknown[] = []
    await consumeSse(new Response(body), (event, data) => events.push([event, data]))
    expect(events).toEqual([['delta', { text: '工单质检' }], ['completed', { status: 'COMPLETED' }]])
  })
  it('handles multiline data and rejects malformed JSON', async () => {
    const events: unknown[] = []
    await consumeSse(new Response('event: step\ndata: {"status":\ndata: "RUNNING"}\n\n'), (event, data) => events.push([event, data]))
    expect(events).toEqual([['step', { status: 'RUNNING' }]])
    await expect(consumeSse(new Response('data: broken\n\n'), () => {})).rejects.toThrow()
  })
})
