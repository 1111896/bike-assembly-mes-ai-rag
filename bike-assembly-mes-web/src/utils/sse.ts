/** Incremental UTF-8 SSE decoder; supports CRLF and split network frames. */
export async function consumeSse(response: Response, onEvent: (event: string, data: any) => void) {
  const reader = response.body?.getReader()
  if (!reader) throw new Error('浏览器未返回流式响应')
  const decoder = new TextDecoder()
  let buffer = ''
  function dispatch(frame: string) {
    let event = 'message'
    const data: string[] = []
    for (const line of frame.split(/\r?\n/)) {
      if (line.startsWith('event:')) event = line.slice(6).trim()
      if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''))
    }
    if (data.length) onEvent(event, JSON.parse(data.join('\n')))
  }
  try {
    for (;;) {
      const { value, done } = await reader.read()
      buffer += decoder.decode(value, { stream: !done })
      let boundary: RegExpExecArray | null
      while ((boundary = /\r?\n\r?\n/.exec(buffer))) {
        dispatch(buffer.slice(0, boundary.index))
        buffer = buffer.slice(boundary.index + boundary[0].length)
      }
      if (done) break
    }
    if (buffer.trim()) dispatch(buffer)
  } finally { await reader.cancel().catch(() => {}); reader.releaseLock() }
}
