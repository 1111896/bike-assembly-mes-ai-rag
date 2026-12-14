import { describe, expect, it, vi } from 'vitest'
import { createSseParser } from '../sse'

describe('小程序 SSE 解析', () => {
  it('处理跨分块的事件名、JSON 数据和 CRLF 分隔符', () => {
    const onEvent = vi.fn()
    const parser = createSseParser(onEvent)

    parser.push('event: del')
    parser.push('ta\r\ndata: {"text":"车轮"}\r\n\r\n')
    parser.finish()

    expect(onEvent).toHaveBeenCalledTimes(1)
    expect(onEvent).toHaveBeenCalledWith('delta', { text: '车轮' })
  })

  it('保留多行 data 并解析多个连续事件', () => {
    const onEvent = vi.fn()
    const parser = createSseParser(onEvent)

    parser.push('event: accepted\ndata: {"messageId":1}\n\nevent: completed\ndata: {"status":')
    parser.push('"COMPLETED"}\n\n')
    parser.finish()

    expect(onEvent).toHaveBeenNthCalledWith(1, 'accepted', { messageId: 1 })
    expect(onEvent).toHaveBeenNthCalledWith(2, 'completed', { status: 'COMPLETED' })
  })
})
