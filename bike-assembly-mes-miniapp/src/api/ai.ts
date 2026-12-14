import http from '@/utils/request'
import { API_BASE_URL, STORAGE_KEYS } from '@/constants'
import { idempotencyKey } from '@/utils/idempotencyKey'
import type { AiConversation, AiConversationMessage, AiQueryRequest } from '@/types/ai'
import { consumeSseChunk, createSseParser } from '@/utils/sse'

const BASE = '/app/ai/conversations'

export function listAiConversations(): Promise<AiConversation[]> {
  return http.get(`${BASE}`, { showLoading: false })
}

export function getAiConversation(id: number): Promise<AiConversation> {
  return http.get(`${BASE}/${id}`, { showLoading: false })
}

export function createAiConversation(): Promise<AiConversation> {
  return http.post(`${BASE}`, { retrievalMode: 'RAG' }, { showLoading: false })
}

export function renameAiConversation(id: number, title: string): Promise<void> {
  return http.put(`${BASE}/${id}`, { title }, { showLoading: false })
}

export function deleteAiConversation(id: number): Promise<void> {
  return http.delete(`${BASE}/${id}`, { showLoading: false })
}

export function streamAiConversation(
  id: number,
  data: AiQueryRequest,
  onEvent: (event: string, payload: any) => void,
  retried = false,
  retryContext?: { action: string; key: string },
): Promise<void> {
  const url = `${BASE}/${id}/messages/stream`
  const action = retryContext?.action || `miniapp:POST:${url}:${Date.now()}:${Math.random()}`
  const key = retryContext?.key || idempotencyKey.getOrCreate(action)
  const token = uni.getStorageSync(STORAGE_KEYS.ACCESS_TOKEN) || uni.getStorageSync(STORAGE_KEYS.TOKEN) || ''
  let completed = false
  let settled = false
  let chunkReceived = false
  const decoder = new TextDecoder()
  const onStreamEvent = (event: string, payload: any) => {
    if (event === 'completed') completed = true
    if (event === 'error') idempotencyKey.clear(action)
    onEvent(event, payload)
  }
  const parser = createSseParser((event, payload) => {
    if (event === 'error') {
      idempotencyKey.clear(action)
      throw new Error(payload?.message || 'AI 暂时无法回答，请稍后重试')
    }
    onStreamEvent(event, payload)
  })

  return new Promise((resolve, reject) => {
    const task: any = uni.request({
      url: API_BASE_URL + url,
      method: 'POST',
      data,
      responseType: 'arraybuffer',
      enableChunked: true,
      header: {
        'Content-Type': 'application/json',
        'Accept': 'text/event-stream',
        'token': token,
        'Idempotency-Key': key,
      },
      success: async (response: any) => {
        if (response.statusCode === 401 && !retried) {
          settled = true
          try {
            await http.get('/app/user/me', { showLoading: false })
            streamAiConversation(id, data, onEvent, true, { action, key }).then(resolve).catch(reject)
          } catch (error) { reject(error) }
          return
        }
        if (response.statusCode < 200 || response.statusCode >= 300) {
          settled = true
          idempotencyKey.clear(action)
          reject(new Error(response.data?.msg || '问答请求失败'))
          return
        }
        try {
          if (!chunkReceived && response.data instanceof ArrayBuffer && response.data.byteLength) {
            consumeSseChunk(parser, decoder.decode(response.data))
          } else if (!chunkReceived && typeof response.data === 'string' && response.data) {
            consumeSseChunk(parser, response.data)
          } else if (chunkReceived) {
            consumeSseChunk(parser, decoder.decode())
          }
          parser.finish()
          if (!completed) {
            settled = true
            reject(new Error('连接中断，请重新打开会话查看回答状态'))
          } else if (!settled) {
            settled = true
            idempotencyKey.clear(action)
            resolve()
          }
        } catch (error) {
          settled = true
          reject(error)
        }
      },
      fail: (error: any) => {
        if (settled) return
        settled = true
        reject(new Error(error?.errMsg || '网络连接失败'))
      },
    })

    if (typeof task?.onChunkReceived === 'function') {
      task.onChunkReceived((event: { data: ArrayBuffer }) => {
        if (settled || !event?.data) return
        try {
          chunkReceived = true
          consumeSseChunk(parser, decoder.decode(event.data, { stream: true }))
        } catch (error) {
          settled = true
          task.abort?.()
          reject(error)
        }
      })
    }

  })
}
