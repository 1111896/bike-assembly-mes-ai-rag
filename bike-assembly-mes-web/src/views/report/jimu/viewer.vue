<template>
  <PageContainer title="自定义报表">
    <div v-if="loading" class="loading-box">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>正在加载报表...</span>
    </div>
    <div v-else-if="error" class="error-box">
      <el-result icon="error" title="加载失败" :sub-title="error">
        <template #extra>
          <el-button type="primary" @click="loadViewer">重新加载</el-button>
        </template>
      </el-result>
    </div>
    <iframe
      v-else
      :src="iframeUrl"
      class="jimu-iframe"
      frameborder="0"
      @load="onIframeLoad"
    />
  </PageContainer>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { getJimuViewUrl } from '@/api/jimuReport'

const iframeUrl = ref('')
const loading = ref(true)
const error = ref('')

async function loadViewer() {
  loading.value = true
  error.value = ''
  try {
    const res = await getJimuViewUrl()
    iframeUrl.value = res.url
  } catch (e: any) {
    error.value = e?.message || '无法连接到报表服务'
  } finally {
    loading.value = false
  }
}

function onIframeLoad() {
  loading.value = false
}

onMounted(loadViewer)
</script>

<style scoped>
.jimu-iframe {
  width: 100%;
  height: calc(100vh - 120px);
  border: none;
}
.loading-box {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 100px 0;
  color: #909399;
  font-size: 16px;
}
.error-box {
  padding: 60px 0;
}
</style>
