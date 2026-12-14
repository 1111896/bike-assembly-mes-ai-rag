<template>
  <view class="ai-page">
    <view class="ai-header">
      <view class="header-copy">
        <text class="header-title">AI 助手</text>
        <text class="header-subtitle">MES 知识与生产作业问答</text>
      </view>
      <view class="header-actions">
        <button class="header-button" :disabled="sending" @click="showHistory = true">历史</button>
        <button class="header-button header-button--primary" :disabled="sending" @click="startNewChat">新对话</button>
      </view>
    </view>

    <scroll-view class="message-scroll" scroll-y :scroll-into-view="scrollTarget" :scroll-with-animation="true">
      <view class="message-list">
        <view v-if="!messages.length && !loadingMessages" class="welcome">
          <view class="welcome-mark"><image src="/static/icons/ai-assistant.svg" mode="aspectFit" /></view>
          <text class="welcome-title">有什么可以帮你？</text>
          <text class="welcome-copy">可以询问工序规范、质量问题、设备维修和生产作业知识。</text>
          <view class="suggestions">
            <view v-for="item in suggestions" :key="item" class="suggestion" @click="useSuggestion(item)">
              <text>{{ item }}</text><text class="suggestion-arrow">›</text>
            </view>
          </view>
        </view>

        <view v-if="loadingMessages" class="loading-state"><view class="loading-dot" /><text>正在加载对话</text></view>
        <view v-for="message in messages" :id="messageAnchor(message)" :key="message.messageId" class="message-row" :class="message.role === 'USER' ? 'message-row--user' : 'message-row--assistant'">
          <view v-if="message.role === 'ASSISTANT'" class="assistant-mark"><image src="/static/icons/ai-assistant.svg" mode="aspectFit" /></view>
          <view class="message-content">
            <text class="message-text">{{ message.content || (message.status === 'RUNNING' ? '正在思考…' : '') }}</text>
            <view v-if="message.status === 'FAILED'" class="message-error" @click="reloadCurrent">回答未完成，点击刷新会话</view>
            <view v-if="message.sources?.length" class="source-list">
              <text class="source-heading">参考资料</text>
              <text v-for="(source, index) in message.sources" :key="`${message.messageId}-${index}`" class="source-item">{{ source }}</text>
            </view>
          </view>
        </view>
        <view id="message-bottom" class="message-bottom" />
      </view>
    </scroll-view>

    <view class="composer-wrap">
      <view class="composer">
        <textarea
          v-model="draft"
          class="composer-input"
          :maxlength="2000"
          :auto-height="true"
          :disabled="sending"
          confirm-type="send"
          placeholder="输入生产或作业问题..."
          @confirm="sendMessage"
        />
        <button class="send-button" :disabled="sending || !draft.trim()" :loading="sending" @click="sendMessage">发送</button>
      </view>
      <text class="composer-note">回答由 AI 生成，请结合现场规范确认</text>
    </view>

    <view v-if="showHistory" class="history-mask" @click="showHistory = false">
      <view class="history-panel" @click.stop>
        <view class="history-heading"><text>最近对话</text><button @click="showHistory = false">关闭</button></view>
        <scroll-view class="history-list" scroll-y>
          <view v-if="loadingHistory" class="history-empty">正在加载...</view>
          <view v-else-if="!conversations.length" class="history-empty">暂无历史对话</view>
          <view v-for="item in conversations" :key="item.conversationId" class="history-item" :class="{ 'history-item--active': item.conversationId === currentId }">
            <view class="history-open" @click="openConversation(item.conversationId)">
              <text class="history-title">{{ item.title || '新建对话' }}</text>
              <text class="history-time">{{ formatTime(item.updatedAt) }}</text>
            </view>
            <view class="history-actions">
              <button @click="renameConversation(item)">重命名</button>
              <button class="delete-button" @click="removeConversation(item)">删除</button>
            </view>
          </view>
        </scroll-view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { createAiConversation, deleteAiConversation, getAiConversation, listAiConversations, renameAiConversation, streamAiConversation } from '@/api/ai'
import { hasPermission } from '@/utils/permission'
import type { AiConversation, AiConversationMessage } from '@/types/ai'

const suggestions = ['质检发现装配间隙偏大，先检查哪些工序？', '设备报修后如何查询处理进度？', '工序报工需要填写哪些信息？']
const conversations = ref<AiConversation[]>([])
const currentId = ref<number | null>(null)
const messages = ref<AiConversationMessage[]>([])
const draft = ref('')
const sending = ref(false)
const loadingHistory = ref(false)
const loadingMessages = ref(false)
const showHistory = ref(false)
const scrollTarget = ref('message-bottom')
let clientMessageId = -1

onLoad(() => {
  if (!hasPermission('app:ai:view')) {
    uni.showToast({ title: '当前账号没有 AI 助手权限', icon: 'none' })
    setTimeout(() => uni.navigateBack(), 400)
  }
})

onShow(() => { void loadHistory() })

async function loadHistory() {
  loadingHistory.value = true
  try {
    conversations.value = await listAiConversations()
    if (currentId.value && !conversations.value.some(item => item.conversationId === currentId.value)) currentId.value = null
  } catch {
    conversations.value = []
  } finally {
    loadingHistory.value = false
  }
}

async function startNewChat() {
  if (sending.value) return
  currentId.value = null
  messages.value = []
  showHistory.value = false
}

async function openConversation(id: number) {
  if (sending.value) return
  showHistory.value = false
  loadingMessages.value = true
  currentId.value = id
  try {
    const conversation = await getAiConversation(id)
    messages.value = conversation.messages || []
    await scrollToBottom()
  } catch {
    messages.value = []
  } finally {
    loadingMessages.value = false
  }
}

function useSuggestion(question: string) {
  draft.value = question
  void sendMessage()
}

async function sendMessage() {
  const question = draft.value.trim()
  if (!question || sending.value) return
  sending.value = true
  draft.value = ''
  try {
    if (!currentId.value) {
      const conversation = await createAiConversation()
      currentId.value = conversation.conversationId
      conversations.value = [conversation, ...conversations.value]
    }
    const userMessage: AiConversationMessage = {
      messageId: clientMessageId--, role: 'USER', content: question, status: 'COMPLETED',
    }
    const answerId = clientMessageId--
    const answer: AiConversationMessage = {
      messageId: answerId, role: 'ASSISTANT', content: '', status: 'RUNNING', sources: [],
    }
    messages.value.push(userMessage, answer)
    await scrollToBottom()
    await streamAiConversation(currentId.value, {
      question, days: 30, retrievalMode: 'RAG', provider: 'LOCAL', maxTokens: 1200,
    }, (event, payload) => {
      const liveAnswer = messages.value.find(message => message.messageId === answerId)
      if (!liveAnswer) return
      if (event === 'delta') liveAnswer.content += payload?.text || ''
      if (event === 'completed') {
        liveAnswer.messageId = payload.messageId || liveAnswer.messageId
        liveAnswer.content = payload.content || liveAnswer.content
        liveAnswer.status = payload.status || 'COMPLETED'
        liveAnswer.sources = payload.sources || []
      }
      void scrollToBottom()
    })
    if (currentId.value) {
      const item = conversations.value.find(conversation => conversation.conversationId === currentId.value)
      if (item) item.title = question.slice(0, 48)
      await loadHistory()
    }
  } catch (error) {
    const latest = messages.value[messages.value.length - 1]
    if (latest?.role === 'ASSISTANT' && latest.status === 'RUNNING') {
      latest.status = 'FAILED'
      latest.content ||= error instanceof Error ? error.message : '请求失败，请稍后重试'
    } else {
      draft.value = question
    }
  } finally {
    sending.value = false
    await scrollToBottom()
  }
}

async function reloadCurrent() {
  if (currentId.value) await openConversation(currentId.value)
}

function renameConversation(item: AiConversation) {
  uni.showModal({
    title: '重命名对话',
    editable: true,
    content: item.title || '',
    placeholderText: '输入对话名称',
    success: async (result: { confirm: boolean; content?: string }) => {
      const title = result.confirm ? (result.content || '').trim() : ''
      if (!title) return
      try {
        await renameAiConversation(item.conversationId, title)
        item.title = title
      } catch { /* request layer reports the error */ }
    },
  } as any)
}

function removeConversation(item: AiConversation) {
  uni.showModal({
    title: '删除对话', content: `确定删除“${item.title || '新建对话'}”吗？`,
    success: async result => {
      if (!result.confirm) return
      try {
        await deleteAiConversation(item.conversationId)
        conversations.value = conversations.value.filter(conversation => conversation.conversationId !== item.conversationId)
        if (currentId.value === item.conversationId) {
          currentId.value = null
          messages.value = []
        }
      } catch { /* request layer reports the error */ }
    },
  })
}

function messageAnchor(message: AiConversationMessage) { return `message-${message.messageId}` }

async function scrollToBottom() {
  await nextTick()
  scrollTarget.value = ''
  await nextTick()
  scrollTarget.value = 'message-bottom'
}

function formatTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `${date.getMonth() + 1}月${date.getDate()}日 ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}
</script>

<style scoped>
.ai-page { display: flex; height: 100vh; flex-direction: column; overflow: hidden; background: #f4f7f8; }
.ai-header { display: flex; min-height: 116rpx; align-items: center; justify-content: space-between; padding: 20rpx 28rpx; border-bottom: 1rpx solid #e4ebeb; background: #fff; }
.header-copy { display: flex; min-width: 0; flex-direction: column; }
.header-title { color: #172c32; font-size: 34rpx; font-weight: 700; }
.header-subtitle { margin-top: 6rpx; color: #718388; font-size: 21rpx; }
.header-actions { display: flex; flex-shrink: 0; gap: 12rpx; margin-left: 16rpx; }
.header-button { height: 64rpx; padding: 0 20rpx; border: 1rpx solid #dce6e5; border-radius: 10rpx; color: #40585d; background: #fff; font-size: 23rpx; line-height: 64rpx; }
.header-button--primary { border-color: #247b70; color: #fff; background: #247b70; }
.message-scroll { min-height: 0; flex: 1; }
.message-list { padding: 30rpx 26rpx 36rpx; }
.welcome { display: flex; flex-direction: column; align-items: center; padding: 70rpx 10rpx 28rpx; }
.welcome-mark { display: flex; width: 104rpx; height: 104rpx; align-items: center; justify-content: center; border: 1rpx solid #d9e8e4; border-radius: 28rpx; background: #eaf5f2; }
.welcome-mark image { width: 60rpx; height: 60rpx; }
.welcome-title { margin-top: 26rpx; color: #1e373d; font-size: 34rpx; font-weight: 700; }
.welcome-copy { max-width: 590rpx; margin-top: 12rpx; color: #78898d; font-size: 23rpx; line-height: 1.6; text-align: center; }
.suggestions { width: 100%; margin-top: 38rpx; }
.suggestion { display: flex; min-height: 82rpx; align-items: center; justify-content: space-between; margin-top: 12rpx; padding: 0 22rpx; border: 1rpx solid #e1e9e8; border-radius: 10rpx; color: #36565a; background: #fff; font-size: 23rpx; }
.suggestion-arrow { margin-left: 14rpx; color: #8aa19e; font-size: 34rpx; }
.message-row { display: flex; align-items: flex-start; margin-bottom: 26rpx; }
.message-row--user { justify-content: flex-end; }
.assistant-mark { display: flex; width: 52rpx; height: 52rpx; flex-shrink: 0; align-items: center; justify-content: center; margin-right: 12rpx; border-radius: 14rpx; background: #e5f2ef; }
.assistant-mark image { width: 34rpx; height: 34rpx; }
.message-content { max-width: 82%; padding: 20rpx 22rpx; border: 1rpx solid #e2e9e8; border-radius: 8rpx; background: #fff; }
.message-row--user .message-content { border-color: #d3eae5; background: #e8f4f1; }
.message-text { color: #2c3e42; font-size: 25rpx; line-height: 1.65; white-space: pre-wrap; overflow-wrap: anywhere; }
.message-error { margin-top: 12rpx; color: #b5473c; font-size: 22rpx; }
.source-list { display: flex; flex-direction: column; margin-top: 18rpx; padding-top: 14rpx; border-top: 1rpx solid #edf1f0; }
.source-heading { margin-bottom: 7rpx; color: #637c7e; font-size: 20rpx; font-weight: 600; }
.source-item { margin-top: 5rpx; color: #758889; font-size: 20rpx; line-height: 1.45; overflow-wrap: anywhere; }
.loading-state { display: flex; align-items: center; justify-content: center; padding: 36rpx; color: #829294; font-size: 22rpx; }
.loading-dot { width: 12rpx; height: 12rpx; margin-right: 12rpx; border-radius: 50%; background: #247b70; }
.message-bottom { height: 2rpx; }
.composer-wrap { flex-shrink: 0; padding: 18rpx 22rpx calc(14rpx + env(safe-area-inset-bottom)); border-top: 1rpx solid #e2e9e8; background: #fff; }
.composer { display: flex; min-height: 84rpx; align-items: flex-end; padding: 10rpx; border: 1rpx solid #dce5e4; border-radius: 10rpx; background: #f9fbfa; }
.composer-input { min-height: 58rpx; max-height: 180rpx; flex: 1; padding: 12rpx; color: #25383d; font-size: 24rpx; line-height: 1.5; }
.send-button { width: 104rpx; height: 64rpx; flex-shrink: 0; margin: 0 0 0 8rpx; padding: 0; border-radius: 8rpx; color: #fff; background: #247b70; font-size: 23rpx; line-height: 64rpx; }
.send-button[disabled] { opacity: .45; }
.composer-note { display: block; margin-top: 10rpx; color: #91a0a1; font-size: 19rpx; text-align: center; }
.history-mask { position: fixed; inset: 0; z-index: 30; display: flex; align-items: flex-end; background: rgba(15, 31, 34, .38); }
.history-panel { display: flex; width: 100%; max-height: 78vh; flex-direction: column; padding-bottom: env(safe-area-inset-bottom); border-radius: 20rpx 20rpx 0 0; background: #fff; }
.history-heading { display: flex; height: 100rpx; flex-shrink: 0; align-items: center; justify-content: space-between; padding: 0 28rpx; border-bottom: 1rpx solid #edf0f0; color: #24373c; font-size: 28rpx; font-weight: 700; }
.history-heading button { margin: 0; padding: 0 10rpx; color: #738589; background: transparent; font-size: 22rpx; }
.history-list { min-height: 160rpx; }
.history-empty { padding: 50rpx 20rpx; color: #89999b; text-align: center; font-size: 23rpx; }
.history-item { display: flex; min-height: 106rpx; align-items: center; justify-content: space-between; padding: 14rpx 24rpx; border-bottom: 1rpx solid #edf1f0; }
.history-item--active { background: #f2f8f6; }
.history-open { display: flex; min-width: 0; flex: 1; flex-direction: column; }
.history-title { color: #2d4145; font-size: 24rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.history-time { margin-top: 7rpx; color: #91a0a1; font-size: 19rpx; }
.history-actions { display: flex; flex-shrink: 0; gap: 8rpx; margin-left: 10rpx; }
.history-actions button { height: 54rpx; margin: 0; padding: 0 12rpx; border: 1rpx solid #dce5e4; border-radius: 8rpx; color: #52676b; background: #fff; font-size: 19rpx; line-height: 52rpx; }
.history-actions .delete-button { color: #aa5048; }
</style>
