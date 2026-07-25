<template>
  <PageContainer title="质检单">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增质检单
      </el-button>
    </template>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input v-model="searchForm.inspectionNo" placeholder="质检单号" clearable />
      <el-input v-model="searchForm.itemName" placeholder="物料名称" clearable />
      <el-input v-model="searchForm.inspector" placeholder="检验员" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="inspectionId" label="ID" width="80" />
      <el-table-column prop="inspectionNo" label="质检单号" width="180" />
      <el-table-column prop="workOrderId" label="关联工单ID" width="120" />
      <el-table-column prop="processId" label="工序ID" width="100" />
      <el-table-column prop="result" label="检验结果" width="100">
        <template #default="{ row }">
          <el-tag :type="resultTagType(row.result)" size="small">
            {{ resultLabel(row.result) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="inspector" label="检验员" width="120" />
      <el-table-column prop="inspectionTime" label="检验时间" width="180" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag>
            {{ inspectionStatusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该质检单吗？" @confirm="handleDelete(row.inspectionId!)">
            <template #reference>
              <el-button type="danger" link size="small">删除</el-button>
            </template>
          </el-popconfirm>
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
      :title="isEdit ? '编辑质检单' : '新增质检单'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="质检单号" prop="inspectionNo">
          <el-input v-model="form.inspectionNo" placeholder="请输入质检单号" />
        </el-form-item>
        <el-form-item label="关联工单ID" prop="workOrderId">
          <el-input-number v-model="form.workOrderId" :min="1" placeholder="请输入关联工单ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="工序ID" prop="processId">
          <el-input-number v-model="form.processId" :min="1" placeholder="请输入工序ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="检验结果" prop="result">
          <el-select v-model="form.result" placeholder="请选择检验结果" style="width: 100%">
            <el-option label="合格(P)" value="P" />
            <el-option label="不合格(F)" value="F" />
          </el-select>
        </el-form-item>
        <el-form-item label="检验员" prop="inspector">
          <el-input v-model="form.inspector" placeholder="请输入检验员" />
        </el-form-item>
        <el-form-item label="检验时间" prop="inspectionTime">
          <el-date-picker
            v-model="form.inspectionTime"
            type="datetime"
            placeholder="请选择检验时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="明细JSON" prop="detailsJson">
          <el-input v-model="form.detailsJson" type="textarea" :rows="3" placeholder="请输入质检明细JSON" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="0">启用</el-radio>
            <el-radio value="1">禁用</el-radio>
          </el-radio-group>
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
import { getQmsInspectionList, createQmsInspection, updateQmsInspection, deleteQmsInspection } from '@/api/qmsInspection'
import type { QmsInspection } from '@/types/api'

const tableData = ref<QmsInspection[]>([])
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
  inspectionNo: '',
  itemName: '',
  inspector: ''
})

const form = reactive<QmsInspection>({
  inspectionNo: '',
  workOrderId: undefined,
  processId: undefined,
  result: '',
  detailsJson: '',
  inspector: '',
  inspectionTime: '',
  status: '0'
})

const rules: FormRules = {
  inspectionNo: [{ required: true, message: '请输入质检单号', trigger: 'blur' }],
  workOrderId: [{ required: true, message: '请选择关联工单', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

const inspectionStatusMap: Record<string, string> = {
  '0': '待检',
  '1': '已录入',
  '2': '已确认',
}

function inspectionStatusLabel(status: string) {
  return inspectionStatusMap[status] || '未知'
}


function resultTagType(result: string): 'success' | 'danger' | 'warning' | 'info' {
  if (result === 'P') return 'success'
  if (result === 'F') return 'danger'
  return 'info'
}

function resultLabel(result: string): string {
  if (result === 'P') return '合格'
  if (result === 'F') return '不合格'
  return result || '未检验'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getQmsInspectionList({ page: query.page, size: query.size, ...searchForm })
    tableData.value = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.inspectionNo = ''
  searchForm.itemName = ''
  searchForm.inspector = ''
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetForm() {
  form.inspectionNo = ''
  form.workOrderId = undefined
  form.processId = undefined
  form.result = ''
  form.detailsJson = ''
  form.inspector = ''
  form.inspectionTime = ''
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: QmsInspection) {
  isEdit.value = true
  editId.value = row.inspectionId
  form.inspectionNo = row.inspectionNo
  form.workOrderId = row.workOrderId
  form.processId = row.processId
  form.result = row.result
  form.detailsJson = row.detailsJson
  form.inspector = row.inspector
  form.inspectionTime = row.inspectionTime || ''
  form.status = row.status
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateQmsInspection(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createQmsInspection({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteQmsInspection(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
