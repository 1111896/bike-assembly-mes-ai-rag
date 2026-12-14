<template>
  <section class="face-history" aria-label="最近的人脸操作记录">
    <div class="history-title"><h3>近期操作记录</h3><small>最近 20 条 · 不记录照片、向量或匹配分数</small></div>
    <p v-if="loading" role="status">正在读取记录…</p>
    <p v-else-if="error" role="status">{{ error }}</p>
    <p v-else-if="!events.length" class="empty-history">暂无记录。新的人脸操作将在这里展示。</p>
    <ol v-else>
      <li v-for="(event, index) in events" :key="index">
        <span class="event-dot" :class="{ failed: event.result === 'FAILURE' }" aria-hidden="true" />
        <div><strong>{{ actions[event.action] || '人脸操作' }}</strong><span :class="{ failure: event.result === 'FAILURE' }">{{ event.result === 'SUCCESS' ? '成功' : '未完成' }}</span><p>{{ event.operator }} · {{ event.occurredAt.replace('T', ' ') }}</p></div>
      </li>
    </ol>
  </section>
</template>

<script setup lang="ts">
import type { FaceEvent } from '@/api/face'
withDefaults(defineProps<{ events: FaceEvent[]; loading?: boolean; error?: string }>(), { loading: false, error: '' })
const actions: Record<string, string> = { ENROLL: '录入人脸', UPDATE: '更新人脸', REVOKE: '撤销授权并停用刷脸', LOGIN: '刷脸登录', SYNC: '模板同步', CLEANUP: '检索向量清理' }
</script>

<style scoped>
.face-history { margin-top: 26px; padding-top: 20px; border-top: 1px solid var(--mes-border-color, #e5e7eb); }
.history-title { display: flex; flex-wrap: wrap; align-items: baseline; gap: 6px 12px; }
h3 { margin: 0; font-size: 15px; }
small, p { color: var(--mes-text-secondary, #6b7280); font-size: 12px; line-height: 1.6; }
ol { list-style: none; margin: 18px 0 0; padding: 0; }
li { display: flex; gap: 14px; padding-bottom: 16px; }
.event-dot { flex: 0 0 8px; height: 8px; margin-top: 6px; border-radius: 50%; background: #69a285; box-shadow: 0 0 0 4px #69a28518; }
.event-dot.failed { background: #cc8a51; }
strong { font-size: 13px; font-weight: 500; }
li div > span { color: #3f8861; margin-left: 10px; font-size: 11px; }
li div > span.failure { color: #b37740; }
li p { margin: 4px 0 0; }
</style>
