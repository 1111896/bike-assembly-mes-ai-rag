/**
 * WebSocket 实时推送封装（模块级单例）。
 *
 * - 连接地址由 VITE_API_BASE_URL 推导（http -> ws），握手携带 token
 * - 30s 心跳，断线指数退避自动重连（上限 30s）
 * - 按 bizType 订阅消息，页面注册/注销回调
 */

export interface WsMessage {
  bizType: string
  eventType: string
  timestamp: string
  data: Record<string, unknown>
}

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

let ws: WebSocket | null = null
let heartbeatTimer: number | null = null
let reconnectTimer: number | null = null
let reconnectAttempts = 0
let manuallyClosed = false

const listeners = new Map<string, Set<(msg: WsMessage) => void>>()

function wsUrl(): string {
  const token = localStorage.getItem('token') || ''
  return API_BASE.replace(/^http/, 'ws') + '/ws?token=' + encodeURIComponent(token)
}

function dispatch(msg: WsMessage): void {
  const handlers = listeners.get(msg.bizType)
  if (!handlers) return
  handlers.forEach(h => {
    try { h(msg) } catch { /* 订阅回调异常不影响其他订阅 */ }
  })
}

function scheduleReconnect(): void {
  if (manuallyClosed || reconnectTimer) return
  reconnectAttempts += 1
  const delay = Math.min(1000 * 2 ** reconnectAttempts, 30000)
  reconnectTimer = window.setTimeout(() => {
    reconnectTimer = null
    connect()
  }, delay)
}

export function connect(): void {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) {
    return
  }
  manuallyClosed = false
  try {
    ws = new WebSocket(wsUrl())
  } catch {
    scheduleReconnect()
    return
  }

  ws.onopen = () => {
    reconnectAttempts = 0
    if (heartbeatTimer) window.clearInterval(heartbeatTimer)
    heartbeatTimer = window.setInterval(() => {
      if (ws && ws.readyState === WebSocket.OPEN) {
        ws.send('ping')
      }
    }, 30000)
  }

  ws.onmessage = (e) => {
    try {
      const data = JSON.parse(e.data as string) as unknown
      if (data === 'pong') return
      dispatch(data as WsMessage)
    } catch { /* 忽略非 JSON/心跳消息 */ }
  }

  ws.onclose = () => {
    if (heartbeatTimer) window.clearInterval(heartbeatTimer)
    heartbeatTimer = null
    ws = null
    scheduleReconnect()
  }

  ws.onerror = () => {
    ws?.close()
  }
}

export function disconnect(): void {
  manuallyClosed = true
  if (reconnectTimer) window.clearTimeout(reconnectTimer)
  reconnectTimer = null
  if (heartbeatTimer) window.clearInterval(heartbeatTimer)
  heartbeatTimer = null
  ws?.close()
  ws = null
}

/** 按业务类型订阅，返回注销函数 */
export function onWsMessage(bizType: string, handler: (msg: WsMessage) => void): () => void {
  if (!listeners.has(bizType)) {
    listeners.set(bizType, new Set())
  }
  listeners.get(bizType)!.add(handler)
  return () => {
    listeners.get(bizType)?.delete(handler)
  }
}

export function useWebSocket() {
  return { connect, disconnect, onWsMessage }
}
