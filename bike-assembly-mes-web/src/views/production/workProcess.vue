<template>
  <PageContainer title="生产工序">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增工序记录
      </el-button>
    </template>

    <!-- 搜索栏（在当前已加载数据中筛选） -->
    <div class="search-bar">
      <el-input v-model="searchForm.operator" placeholder="操作员（本地筛选）" clearable />
      <el-input v-model="searchForm.qcResult" placeholder="质检结果（本地筛选）" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="processRecordId" label="ID" width="80" />
      <el-table-column prop="workOrderId" label="工单 ID" width="100" />
      <el-table-column prop="processId" label="工序 ID" width="100" />
      <el-table-column prop="equipmentId" label="设备 ID" width="100">
        <template #default="{ row }">
          <span :style="{ color: row.equipmentId ? '' : '#909399' }">
            {{ row.equipmentId ?? '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="operator" label="操作员" width="120" />
      <el-table-column prop="startTime" label="开始时间" width="180" />
      <el-table-column prop="endTime" label="结束时间" width="180">
        <template #default="{ row }">
          <span :style="{ color: row.endTime ? '' : '#909399' }">
            {{ row.endTime || '进行中' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="reportQty" label="报工数量" width="100" />
      <el-table-column prop="qcResult" label="质检结果" width="120">
        <template #default="{ row }">
          <el-tag
            v-if="row.qcResult"
            :type="row.qcResult === '1' ? 'success' : row.qcResult === '2' ? 'danger' : 'warning'"
            size="small"
          >
            {{ qcResultLabel(row.qcResult) }}
          </el-tag>
          <span v-else style="color: #909399">待检</span>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="processStatusTagType(row.status)" size="small">
            {{ processStatusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="180" />
      <el-table-column label="操作" min-width="250" fixed="right">
        <template #default="{ row }">
          <!-- V3.4 状态依赖操作按钮 -->
          <!-- 质检通过/质检驳回已废弃：所有质检判定必须通过质检单确认流程 -->
          <el-button v-if="row.status === '3'" type="info" link size="small" @click="handleViewInspection(row.processRecordId)">查看质检单</el-button>
          <el-button v-if="row.status === '5'" type="warning" link size="small" @click="handleReworkStart(row.processRecordId)">发起返工</el-button>
          <el-button v-if="row.status === '6'" type="primary" link size="small" @click="handleReworkComplete(row.processRecordId)">返工完成</el-button>
          <el-button v-if="row.status === '0' || row.status === '9'" type="warning" link size="small" @click="handleSkipProcess(row.processRecordId)">跳过</el-button>
          <el-button v-if="row.status === '0'" type="danger" link size="small" @click="handleCancelProcess(row.processRecordId)">取消</el-button>
          <!-- 基础操作（非终态） -->
          <el-button v-if="row.status !== '2' && row.status !== '7' && row.status !== '8'" type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- V2.3 分页 -->
    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[15, 30, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="fetchList"
        @size-change="fetchList"
      />
    </div>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑工序记录' : '新增工序记录'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="!isEdit"
        title="调试功能：仅管理员可用。新增的工序记录初始状态为待开始，开始/报工/质检等操作请通过小程序状态机流程完成。"
        type="warning"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="工单 ID" prop="workOrderId">
          <el-input-number
            v-model="form.workOrderId"
            :min="1"
            placeholder="请输入工单 ID"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="工序 ID" prop="processId">
          <el-input-number
            v-model="form.processId"
            :min="1"
            placeholder="请输入工序 ID"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="设备 ID" prop="equipmentId">
          <el-input-number
            v-model="form.equipmentId"
            :min="1"
            placeholder="请输入设备 ID（选填）"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import {
  getProWorkProcessList, createProWorkProcess, updateProWorkProcess,
  reworkStartWorkProcess, reworkCompleteWorkProcess,
  skipWorkProcess, cancelWorkProcess
} from '@/api/proWorkProcess'
import { getQmsInspectionList } from '@/api/qmsInspection'
import type { ProWorkProcess } from '@/types/api'
import {
  WORK_PROCESS_STATUS_MAP, QC_RESULT_MAP,
  getStatusLabel, getStatusTagType
} from '@/constants/statusMap'

const tableData = ref<ProWorkProcess[]>([])
const loading = ref(false)
const total = ref(0)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const query = reactive({
  page: 1,
  size: 15
})

const searchForm = reactive({
  operator: '',
  qcResult: ''
})

const form = reactive<ProWorkProcess>({
  workOrderId: undefined,
  processId: undefined,
  equipmentId: undefined,
  operator: '',
  startTime: '',
  endTime: '',
  reportQty: 0,
  qcResult: '',
  status: '0'  // 后端强制覆盖，前端表单不展示
})

function getFormRules(_isEdit: boolean): FormRules {
  return {
    workOrderId: [{ required: true, message: '请输入工单 ID', trigger: 'change' }],
    processId: [{ required: true, message: '请输入工序 ID', trigger: 'change' }]
    // equipmentId: 选填，状态/时间/数量/操作员等由状态机端点控制，不允许手动填写
  }
}

const rules = ref<FormRules>(getFormRules(false))

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getProWorkProcessList({ page: query.page, size: query.size })
    const allData: ProWorkProcess[] = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
    // 前端本地筛选（仅作用于当前页；服务端筛选后续版本再做）
    const op = searchForm.operator.trim().toLowerCase()
    const qc = searchForm.qcResult.trim().toLowerCase()
    tableData.value = allData.filter(item => {
      const matchOp = !op || (item.operator || '').toLowerCase().includes(op)
      const matchQc = !qc || (item.qcResult || '').toLowerCase().includes(qc)
      return matchOp && matchQc
    })
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.operator = ''
  searchForm.qcResult = ''
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
  fetchList()
}

// V3.4: 使用集中状态映射
const qcResultLabel = (code: string) => getStatusLabel(QC_RESULT_MAP, code)
const processStatusLabel = (status: string) => getStatusLabel(WORK_PROCESS_STATUS_MAP, status)
const processStatusTagType = (status: string) => getStatusTagType(WORK_PROCESS_STATUS_MAP, status)

function resetForm() {
  form.workOrderId = undefined
  form.processId = undefined
  form.equipmentId = undefined
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  rules.value = getFormRules(false)
  dialogVisible.value = true
}

function handleEdit(row: ProWorkProcess) {
  isEdit.value = true
  editId.value = row.processRecordId
  form.workOrderId = row.workOrderId
  form.processId = row.processId
  form.equipmentId = row.equipmentId
  rules.value = getFormRules(true)
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateProWorkProcess(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createProWorkProcess({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

// ==================== V3.4 状态转换操作 ====================

// 质检通过/质检驳回已废弃：所有质检判定必须通过质检单确认流程。
// 查看工序关联的质检单，跳转到质检管理页面。
async function handleViewInspection(processRecordId: number) {
  try {
    const res = await getQmsInspectionList({ processRecordId } as any)
    const records = res?.records ?? []
    if (records.length === 0) {
      ElMessage.warning('该工序暂无关联质检单')
      return
    }
    // 跳转到质检管理页面
    const latest = records[0]
    window.open(`/qms-inspection?inspectionId=${latest.inspectionId}`, '_blank')
  } catch {
    ElMessage.warning('查询质检单失败，请前往质检管理页面查看')
  }
}

async function handleReworkStart(id: number) {
  try {
    await reworkStartWorkProcess(id)
    ElMessage.success('已发起返工')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}

async function handleReworkComplete(id: number) {
  try {
    await reworkCompleteWorkProcess(id)
    ElMessage.success('返工已完成，待复检')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}

async function handleSkipProcess(id: number) {
  try {
    await skipWorkProcess(id)
    ElMessage.success('工序已跳过')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}

async function handleCancelProcess(id: number) {
  try {
    await cancelWorkProcess(id)
    ElMessage.success('工序已取消')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
