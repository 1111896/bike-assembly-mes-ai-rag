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
      <el-button type="primary" @click="fetchList">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="inspectionId" label="ID" width="80" />
      <el-table-column prop="inspectionNo" label="质检单号" width="160" />
      <el-table-column prop="orderNo" label="关联工单号" width="160" />
      <el-table-column prop="itemCode" label="物料编码" width="140" />
      <el-table-column prop="itemName" label="物料名称" width="140" />
      <el-table-column prop="inspectionType" label="检验类型" width="120" />
      <el-table-column prop="inspectionResult" label="检验结果" width="100">
        <template #default="{ row }">
          <el-tag :type="resultTagType(row.inspectionResult)" size="small">
            {{ row.inspectionResult || '未检验' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="inspector" label="检验员" width="100" />
      <el-table-column prop="inspectionTime" label="检验时间" width="180" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该质检单吗？" @confirm="handleDelete(row.inspectionId)">
            <template #reference>
              <el-button type="danger" link size="small">删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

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
        <el-form-item label="关联工单号" prop="orderNo">
          <el-input v-model="form.orderNo" placeholder="请输入关联工单号" />
        </el-form-item>
        <el-form-item label="物料编码" prop="itemCode">
          <el-input v-model="form.itemCode" placeholder="请输入物料编码" />
        </el-form-item>
        <el-form-item label="物料名称" prop="itemName">
          <el-input v-model="form.itemName" placeholder="请输入物料名称" />
        </el-form-item>
        <el-form-item label="检验类型" prop="inspectionType">
          <el-select v-model="form.inspectionType" placeholder="请选择检验类型" style="width: 100%">
            <el-option label="来料检验" value="IQC" />
            <el-option label="过程检验" value="IPQC" />
            <el-option label="成品检验" value="FQC" />
            <el-option label="出货检验" value="OQC" />
          </el-select>
        </el-form-item>
        <el-form-item label="检验结果" prop="inspectionResult">
          <el-select v-model="form.inspectionResult" placeholder="请选择检验结果" style="width: 100%">
            <el-option label="合格" value="合格" />
            <el-option label="不合格" value="不合格" />
            <el-option label="待复检" value="待复检" />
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
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="请输入备注" />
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
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const searchForm = reactive({
  inspectionNo: '',
  itemName: '',
  inspector: ''
})

const form = reactive<QmsInspection>({
  inspectionNo: '',
  orderNo: '',
  itemCode: '',
  itemName: '',
  inspectionType: '',
  inspectionResult: '',
  inspector: '',
  inspectionTime: '',
  remark: '',
  status: '0'
})

const rules: FormRules = {
  inspectionNo: [{ required: true, message: '请输入质检单号', trigger: 'blur' }],
  itemCode: [{ required: true, message: '请输入物料编码', trigger: 'blur' }],
  itemName: [{ required: true, message: '请输入物料名称', trigger: 'blur' }],
  inspectionType: [{ required: true, message: '请选择检验类型', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

function resultTagType(result: string): 'success' | 'danger' | 'warning' | 'info' {
  if (result === '合格') return 'success'
  if (result === '不合格') return 'danger'
  if (result === '待复检') return 'warning'
  return 'info'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getQmsInspectionList(searchForm)
    tableData.value = Array.isArray(res) ? res : (res?.records || [])
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.inspectionNo = ''
  searchForm.itemName = ''
  searchForm.inspector = ''
  fetchList()
}

function resetForm() {
  form.inspectionNo = ''
  form.orderNo = ''
  form.itemCode = ''
  form.itemName = ''
  form.inspectionType = ''
  form.inspectionResult = ''
  form.inspector = ''
  form.inspectionTime = ''
  form.remark = ''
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
  form.orderNo = row.orderNo
  form.itemCode = row.itemCode
  form.itemName = row.itemName
  form.inspectionType = row.inspectionType
  form.inspectionResult = row.inspectionResult
  form.inspector = row.inspector
  form.inspectionTime = row.inspectionTime || ''
  form.remark = row.remark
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
