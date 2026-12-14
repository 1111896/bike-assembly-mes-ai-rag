export type AiRetrievalMode = 'RAG' | 'GRAPHRAG' | 'FUSED'

export interface AiConversationMessage {
  messageId: number
  role: 'USER' | 'ASSISTANT'
  content: string
  status: 'RUNNING' | 'COMPLETED' | 'FAILED' | string
  sources?: string[]
  createdAt?: string
}

export interface AiConversation {
  conversationId: number
  title: string
  retrievalMode: AiRetrievalMode
  createdAt?: string
  updatedAt?: string
  messages?: AiConversationMessage[]
}

export interface AiQueryRequest {
  question: string
  days: number
  retrievalMode: AiRetrievalMode
  provider: 'CLOUD' | 'LOCAL'
  maxTokens: number
}
