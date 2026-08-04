<template>
  <PageContainer title="质检单管理">
    <div class="search-bar">
      <el-input v-model="searchForm.inspectionNo" placeholder="质检单号" clearable style="width:180px" @keyup.enter="handleSearch" />
      <el-input v-model="searchForm.itemName" placeholder="物料名称" clearable style="width:160px" @keyup.enter="handleSearch" />
      <el-input v-model="searchForm.inspector" placeholder="检验人" clearable style="width:140px" @keyup.enter="handleSearch" />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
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
      <el-table-column label="操作" min-width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status === '0'" type="primary" link size="small" @click="openResultDialog(row)">录入结果</el-button>
          <el-button v-if="row.status === '1'" type="success" link size="small" @click="handleConfirm(row)">确认</el-button>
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

    <!-- 录入质检结果 -->
    <el-dialog v-model="resultDialogVisible" title="录入质检结果" width="660px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="质检单号">
          <span>{{ currentRow?.inspectionNo }}</span>
        </el-form-item>
        <el-form-item label="检验结论" required>
          <el-radio-group v-model="form.result">
            <el-radio value="P">合格</el-radio>
            <el-radio value="F">不合格</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="items.length > 0" label="质检项">
          <el-table :data="items" border size="small" max-height="320">
            <el-table-column prop="itemName" label="质检项" min-width="130" />
            <el-table-column prop="standard" label="标准" min-width="150" show-overflow-tooltip />
            <el-table-column label="结果" width="150">
              <template #default="{ row }">
                <el-radio-group v-model="itemResults[row.inspectionItemId!]">
                  <el-radio value="P">合格</el-radio>
                  <el-radio value="F">不合格</el-radio>
                </el-radio-group>
              </template>
            </el-table-column>
            <el-table-column label="备注" width="150">
              <template #default="{ row }">
                <el-input v-model="itemNotes[row.inspectionItemId!]" placeholder="实测情况" size="small" />
              </template>
            </el-table-column>
          </el-table>
        </el-form-item>

        <el-form-item v-else label="明细JSON">
          <el-input v-model="form.detailsJson" type="textarea" :rows="5" placeholder='[] 或 [{"itemName":"...","result":"P"}]' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resultDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitResult">提交</el-button>
      </template>
    </el-dialog>

    <!-- 质检单详情 -->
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import {
  getQmsInspectionList,
  enterInspectionResult,
  confirmInspection,
  type EnterInspectionResultPayload
} from '@/api/qmsInspection'
import { getQmsInspectionItemList } from '@/api/qmsInspectionItem'
import { idempotencyKey } from '@/utils/idempotencyKey'
import type { QmsInspection, QmsInspectionItem } from '@/types/api'

const tableData = ref<QmsInspection[]>([])
const total = ref(0)
const loading = ref(false)
const submitting = ref(false)

const query = reactive({ page: 1, size: 15 })
const searchForm = reactive({ inspectionNo: '', itemName: '', inspector: '' })

const resultDialogVisible = ref(false)
const detailDialogVisible = ref(false)
const currentRow = ref<QmsInspection>()
const items = ref<QmsInspectionItem[]>([])
const itemResults = reactive<Record<number, string>>({})
const itemNotes = reactive<Record<number, string>>({})
const form = reactive({ result: '', detailsJson: '[]' })
const detailJsonText = ref('')

onMounted(() => {
  fetchList()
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

async function openResultDialog(row: QmsInspection) {
  currentRow.value = row
  form.result = ''
  form.detailsJson = '[]'
  Object.keys(itemResults).forEach((k) => delete itemResults[Number(k)])
  Object.keys(itemNotes).forEach((k) => delete itemNotes[Number(k)])
  items.value = []

  // 按工序加载质检项，逐项录入；无质检项时退回 JSON 录入
  if (row.processId != null) {
    try {
      const res = await getQmsInspectionItemList({ page: 1, size: 500 })
      const list = Array.isArray(res?.records) ? res.records : []
      items.value = list.filter((it) => it.processId === row.processId && it.status === '0')
    } catch {
      items.value = []
    }
  }
  resultDialogVisible.value = true
}

function buildDetailsJson(): string | null {
  if (items.value.length > 0) {
    const missing = items.value.some((it) => !itemResults[it.inspectionItemId!])
    if (missing) {
      ElMessage.warning('请为每个质检项选择合格/不合格')
      return null
    }
    const arr = items.value.map((it) => ({
      itemName: it.itemName,
      standard: it.standard || '',
      result: itemResults[it.inspectionItemId!] || '',
      note: itemNotes[it.inspectionItemId!] || ''
    }))
    return JSON.stringify(arr)
  }
  try {
    const parsed = JSON.parse(form.detailsJson || '[]')
    if (!Array.isArray(parsed)) throw new Error('not array')
    return JSON.stringify(parsed)
  } catch {
    ElMessage.warning('明细JSON格式不正确，应为数组')
    return null
  }
}

async function submitResult() {
  if (!currentRow.value) return
  if (!form.result) {
    ElMessage.warning('请选择检验结论：合格或不合格')
    return
  }
  const detailsJson = buildDetailsJson()
  if (detailsJson == null) return

  const id = currentRow.value.inspectionId!
  const idmActionKey = `inspection-result-${id}`
  submitting.value = true
  try {
    const key = idempotencyKey.getExisting(idmActionKey) ?? idempotencyKey.getOrCreate(idmActionKey)
    const payload: EnterInspectionResultPayload = { result: form.result, detailsJson }
    await enterInspectionResult(id, payload, key)
    idempotencyKey.clear(idmActionKey)
    ElMessage.success('质检结果已录入')
    resultDialogVisible.value = false
    fetchList()
  } catch {
    // 错误已由 request 拦截器统一提示
  } finally {
    submitting.value = false
  }
}

async function handleConfirm(row: QmsInspection) {
  try {
    await ElMessageBox.confirm(
      `确认质检单 ${row.inspectionNo} 的结果吗？确认后将联动更新工序状态并解锁下一道工序。`,
      '确认质检',
      { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
    )
  } catch {
    return
  }

  const idmActionKey = `inspection-confirm-${row.inspectionId!}`
  try {
    const key = idempotencyKey.getExisting(idmActionKey) ?? idempotencyKey.getOrCreate(idmActionKey)
    await confirmInspection(row.inspectionId!, key)
    idempotencyKey.clear(idmActionKey)
    ElMessage.success('质检已确认')
    fetchList()
  } catch {
    // 错误已由 request 拦截器统一提示
  }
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
