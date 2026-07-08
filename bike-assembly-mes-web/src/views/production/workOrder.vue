<template>
  <PageContainer title="工单管理">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增工单
      </el-button>
    </template>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input v-model="searchForm.orderNo" placeholder="工单号" clearable />
      <el-input v-model="searchForm.productName" placeholder="产品名称" clearable />
      <el-button type="primary" @click="fetchList">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="orderId" label="ID" width="80" />
      <el-table-column prop="orderNo" label="工单号" width="160" />
      <el-table-column prop="productCode" label="产品编码" width="140" />
      <el-table-column prop="productName" label="产品名称" width="140" />
      <el-table-column prop="quantity" label="数量" width="80" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag
            :type="statusTagType(row.status)"
            size="small"
          >{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="planStartTime" label="计划开始" width="180" />
      <el-table-column prop="planEndTime" label="计划结束" width="180" />
      <el-table-column prop="actualStartTime" label="实际开始" width="180" />
      <el-table-column prop="actualEndTime" label="实际结束" width="180" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该工单吗？" @confirm="handleDelete(row.orderId)">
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
      :title="isEdit ? '编辑工单' : '新增工单'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="工单号" prop="orderNo">
          <el-input v-model="form.orderNo" placeholder="请输入工单号" />
        </el-form-item>
        <el-form-item label="产品编码" prop="productCode">
          <el-input v-model="form.productCode" placeholder="请输入产品编码" />
        </el-form-item>
        <el-form-item label="产品名称" prop="productName">
          <el-input v-model="form.productName" placeholder="请输入产品名称" />
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input-number v-model="form.quantity" :min="1" placeholder="请输入数量" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option label="待生产" value="0" />
            <el-option label="生产中" value="1" />
            <el-option label="已完成" value="2" />
            <el-option label="已关闭" value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划开始" prop="planStartTime">
          <el-date-picker
            v-model="form.planStartTime"
            type="datetime"
            placeholder="请选择计划开始时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="计划结束" prop="planEndTime">
          <el-date-picker
            v-model="form.planEndTime"
            type="datetime"
            placeholder="请选择计划结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="实际开始" prop="actualStartTime">
          <el-date-picker
            v-model="form.actualStartTime"
            type="datetime"
            placeholder="请选择实际开始时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="实际结束" prop="actualEndTime">
          <el-date-picker
            v-model="form.actualEndTime"
            type="datetime"
            placeholder="请选择实际结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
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
import { getProWorkOrderList, createProWorkOrder, updateProWorkOrder, deleteProWorkOrder } from '@/api/proWorkOrder'
import type { ProWorkOrder } from '@/types/api'

const tableData = ref<ProWorkOrder[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const searchForm = reactive({
  orderNo: '',
  productName: ''
})

const form = reactive<ProWorkOrder>({
  orderNo: '',
  productCode: '',
  productName: '',
  quantity: 1,
  status: '0',
  planStartTime: '',
  planEndTime: '',
  actualStartTime: '',
  actualEndTime: ''
})

const rules: FormRules = {
  orderNo: [{ required: true, message: '请输入工单号', trigger: 'blur' }],
  productCode: [{ required: true, message: '请输入产品编码', trigger: 'blur' }],
  productName: [{ required: true, message: '请输入产品名称', trigger: 'blur' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

function statusTagType(status: string): 'info' | 'warning' | 'success' | 'danger' | '' {
  const map: Record<string, 'info' | 'warning' | 'success' | 'danger' | ''> = {
    '0': 'info',
    '1': 'warning',
    '2': 'success',
    '3': 'danger'
  }
  return map[status] || 'info'
}

function statusLabel(status: string): string {
  const map: Record<string, string> = {
    '0': '待生产',
    '1': '生产中',
    '2': '已完成',
    '3': '已关闭'
  }
  return map[status] || '未知'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getProWorkOrderList(searchForm)
    tableData.value = Array.isArray(res) ? res : (res?.records || [])
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.orderNo = ''
  searchForm.productName = ''
  fetchList()
}

function resetForm() {
  form.orderNo = ''
  form.productCode = ''
  form.productName = ''
  form.quantity = 1
  form.status = '0'
  form.planStartTime = ''
  form.planEndTime = ''
  form.actualStartTime = ''
  form.actualEndTime = ''
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: ProWorkOrder) {
  isEdit.value = true
  editId.value = row.orderId
  form.orderNo = row.orderNo
  form.productCode = row.productCode
  form.productName = row.productName
  form.quantity = row.quantity
  form.status = row.status
  form.planStartTime = row.planStartTime || ''
  form.planEndTime = row.planEndTime || ''
  form.actualStartTime = row.actualStartTime || ''
  form.actualEndTime = row.actualEndTime || ''
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateProWorkOrder(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createProWorkOrder({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteProWorkOrder(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
