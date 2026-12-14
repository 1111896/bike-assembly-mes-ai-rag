<template>
  <section class="archive-panel">
    <header><div><h3>我的历史报表</h3><p>仅当前账号可访问 · 自动保留 30 天</p></div><el-button text :loading="loading" @click="load">刷新</el-button></header>
    <el-table :data="archives" v-loading="loading" size="small" empty-text="还没有归档报表">
      <el-table-column prop="fileName" label="文件" min-width="210" />
      <el-table-column label="数据范围" width="100"><template #default="{ row }">{{ row.dataScope }}</template></el-table-column>
      <el-table-column label="大小" width="100"><template #default="{ row }">{{ formatSize(row.fileSize) }}</template></el-table-column>
      <el-table-column prop="createTime" label="生成时间" min-width="170" />
      <el-table-column prop="expiresAt" label="过期时间" min-width="170" />
      <el-table-column label="操作" width="90"><template #default="{ row }"><el-button link type="primary" :loading="downloading === row.archiveId" @click="download(row)">下载</el-button></template></el-table-column>
    </el-table>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { downloadReportArchive, getReportArchives, type ReportArchive } from '@/api/report'

const archives = ref<ReportArchive[]>([])
const loading = ref(false)
const downloading = ref<number>()
onMounted(load)

async function load() {
  loading.value = true
  try { archives.value = await getReportArchives() }
  finally { loading.value = false }
}
function formatSize(bytes: number) { return bytes < 1024 ? `${bytes} B` : `${(bytes / 1024).toFixed(1)} KB` }
async function download(archive: ReportArchive) {
  downloading.value = archive.archiveId
  try {
    const response = await downloadReportArchive(archive.archiveId)
    const url = URL.createObjectURL(response.data as Blob)
    const link = document.createElement('a')
    link.href = url; link.download = archive.fileName; link.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch { ElMessage.error('下载失败，报表可能已过期或权限已变化') }
  finally { downloading.value = undefined }
}
</script>

<style scoped>
.archive-panel { margin-top: 24px; padding: 16px; border: 1px solid var(--el-border-color-lighter); border-radius: 8px; background: var(--el-bg-color); }
header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
h3 { margin: 0; font-size: 16px; }
p { margin: 4px 0 0; color: var(--el-text-color-secondary); font-size: 12px; }
</style>
