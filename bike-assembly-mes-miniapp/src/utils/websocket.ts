import { API_BASE_URL } from '@/constants'

/** WebSocket 推送消息（与后端 WsMessageDTO 对齐） */
export interface WsMessage {
  bizType: string
  eventType: string
  timestamp: string
  data: Record<string, unknown>
}

let socket: UniApp.SocketTask | null = null
let heartbeatTimer: number | null = null

/**
 * 连接 WebSocket（握手携带 token），收到业务消息回调 onMessage。
 * 模块级单例：重复调用返回已有连接；断线后 closeWs 置空以便重连。
 */
export function connectWs(onMessage: (msg: WsMessage) => void): UniApp.SocketTask {
  if (socket) return socket

  const token = uni.getStorageSync('accessToken') || uni.getStorageSync('token') || ''
  const url = API_BASE_URL.replace(/^http/, 'ws') + '/ws?token=' + encodeURIComponent(String(token))

  socket = uni.connectSocket({ url, complete: () => { /* 忽略 */ } })

  socket.onOpen(() => {
    // 30s 心跳，保持连接
    heartbeatTimer = setInterval(() => {
      uni.sendSocketMessage({ data: 'ping' })
    }, 30000) as unknown as number
  })

  socket.onMessage((res) => {
    try {
      const data = JSON.parse(res.data as string) as unknown
      if (data === 'pong') return
      onMessage(data as WsMessage)
    } catch {
      // 忽略非 JSON / 心跳消息
    }
  })

  socket.onClose(() => {
    if (heartbeatTimer) clearInterval(heartbeatTimer)
    heartbeatTimer = null
    socket = null
  })

  return socket
}

/** 关闭连接并清理心跳（页面 onHide/onUnload 调用） */
export function closeWs(): void {
  if (heartbeatTimer) clearInterval(heartbeatTimer)
  heartbeatTimer = null
  if (socket) {
    socket.close({})
    socket = null
  }
}
