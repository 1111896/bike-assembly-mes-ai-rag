export interface SseParser {
  push(chunk: string): void
  finish(): void
}

export function createSseParser(onEvent: (event: string, payload: any) => void): SseParser {
  let buffer = ''
  let eventName = 'message'
  let dataLines: string[] = []

  function dispatch() {
    if (!dataLines.length) {
      eventName = 'message'
      return
    }
    const raw = dataLines.join('\n')
    dataLines = []
    const currentEvent = eventName
    eventName = 'message'
    onEvent(currentEvent, raw ? JSON.parse(raw) : {})
  }

  return {
    push(chunk: string) {
      buffer += chunk
      let boundary = buffer.indexOf('\n')
      while (boundary >= 0) {
        let line = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 1)
        if (line.endsWith('\r')) line = line.slice(0, -1)
        if (!line) dispatch()
        else if (line.startsWith('event:')) eventName = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart())
        boundary = buffer.indexOf('\n')
      }
    },
    finish() {
      if (buffer) {
        const tail = buffer
        buffer = ''
        this.push(`${tail}\n\n`)
      }
      dispatch()
    },
  }
}

export function consumeSseChunk(parser: SseParser, chunk: string): void {
  parser.push(chunk)
}
