<template>
  <PageContainer title="质检单总览（只读）">
    <div class="search-bar">
      <el-input v-model="searchForm.inspectionNo" placeholder="质检单号" clearable style="width:180px" @keyup.enter="handleSearch" />
      <el-input v-model="searchForm.itemName" placeholder="物料名称" clearable style="width:160px" @keyup.enter="handleSearch" />
      <el-input v-model="searchForm.inspector" placeholder="检验人" clearable style="width:140px" @keyup.enter="handleSearch" />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
      <el-tag type="info" size="small" style="align-self:center">质检录入/确认在小程序端操作</el-tag>
    </div>

    <el-table :data="tableData" v-loading="loading" border stripe empty-text="暂无数据">
      <el-table-column prop="inspectionNo" label="质检单号" min-width="180" />
      <el-table-column prop="workOrderId" label="工单ID" width="90" />
      <el-table-column prop="processId" label="工序ID" width="90" />
      <el-table-column prop="inspectionRound" label="轮次" width="70" />
      <el-table-column prop="inspector" label="检验人" width="110" />
      <el-table-column prop="inspectionTime" label="检验时间" min-width="160" />
      <el-table-column label="结果" width="90">
        <template #default="{ row }">
          <el-tag :type="resultTagType(row.result)" size="small">{{ resultLabel(row.result) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button type="info" link size="small" @click="openDetail(row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        layout="total, prev, pager, next, sizes"
        :page-sizes="[10, 15, 20, 50]"
        @current-change="fetchList"
        @size-change="handleSizeChange"
      />
    </div>

    <!-- 质检单详情（只读） -->
    <el-dialog v-model="detailDialogVisible" title="质检单详情" width="760px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="质检单号">{{ currentRow?.inspectionNo }}</el-descriptions-item>
        <el-descriptions-item label="轮次">{{ currentRow?.inspectionRound ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="工单ID">{{ currentRow?.workOrderId }}</el-descriptions-item>
        <el-descriptions-item label="工序ID">{{ currentRow?.processId ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="检验人">{{ currentRow?.inspector || '-' }}</el-descriptions-item>
        <el-descriptions-item label="检验时间">{{ currentRow?.inspectionTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="结果">{{ resultLabel(currentRow?.result ?? '') }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusLabel(currentRow?.status ?? '') }}</el-descriptions-item>
        <el-descriptions-item label="确认人">{{ currentRow?.confirmedBy || '-' }}</el-descriptions-item>
        <el-descriptions-item label="确认时间">{{ currentRow?.confirmTime || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="detail-json">
        <pre>{{ detailJsonText }}</pre>
      </div>
    </el-dialog>
  </PageContainer>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { useWebSocket } from '@/utils/useWebSocket'
import { useRoute } from 'vue-router'
import PageContainer from '@/components/PageContainer.vue'
import { getQmsInspectionList } from '@/api/qmsInspection'
import type { QmsInspection } from '@/types/api'

const tableData = ref<QmsInspection[]>([])
const total = ref(0)
const loading = ref(false)

let offWs: (() => void) | null = null
const query = reactive({ page: 1, size: 15 })
const searchForm = reactive({ inspectionNo: '', itemName: '', inspector: '' })

const detailDialogVisible = ref(false)
const currentRow = ref<QmsInspection>()
const detailJsonText = ref('')
const route = useRoute()

onMounted(() => {
  const q = route.query.inspectionNo
  if (typeof q === 'string' && q) {
    searchForm.inspectionNo = q
  }
  fetchList()
  const ws = useWebSocket()
  ws.connect()
  offWs = ws.onWsMessage('QUALITY', () => fetchList())
})

onUnmounted(() => {
  offWs?.()
})

async function fetchList() {
  loading.value = true
  try {
    const params: Record<string, unknown> = { page: query.page, size: query.size }
    Object.keys(searchForm).forEach((k) => {
      const value = (searchForm as Record<string, string>)[k]
      if (value) params[k] = value
    })
    const res = await getQmsInspectionList(params)
    tableData.value = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
  } catch {
    // 错误已由 request 拦截器统一提示
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetSearch() {
  searchForm.inspectionNo = ''
  searchForm.itemName = ''
  searchForm.inspector = ''
  query.page = 1
  fetchList()
}

function handleSizeChange() {
  query.page = 1
  fetchList()
}

function openDetail(row: QmsInspection) {
  currentRow.value = row
  try {
    const parsed = JSON.parse(row.detailsJson || '[]')
    detailJsonText.value = JSON.stringify(parsed, null, 2)
  } catch {
    detailJsonText.value = row.detailsJson || '[]'
  }
  detailDialogVisible.value = true
}

function statusLabel(status: string): string {
  const map: Record<string, string> = { '0': '待检验', '1': '已录入', '2': '已确认' }
  return map[status] || '未知'
}

function statusTagType(status: string): 'warning' | 'primary' | 'success' | 'info' {
  if (status === '0') return 'warning'
  if (status === '1') return 'primary'
  if (status === '2') return 'success'
  return 'info'
}

function resultLabel(result: string): string {
  if (result === 'P' || result === '1') return '合格'
  if (result === 'F' || result === '2') return '不合格'
  if (result === '0') return '待检'
  return '未检验'
}

function resultTagType(result: string): 'success' | 'danger' | 'info' {
  if (result === 'P' || result === '1') return 'success'
  if (result === 'F' || result === '2') return 'danger'
  return 'info'
}
</script>

<style scoped>
.search-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.detail-json {
  margin-top: 14px;
  max-height: 300px;
  overflow: auto;
  background: #f6f8fb;
  border-radius: 6px;
  padding: 12px;
}

.detail-json pre {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
