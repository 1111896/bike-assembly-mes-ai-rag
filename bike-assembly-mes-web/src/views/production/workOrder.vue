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
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="workOrderId" label="ID" width="80" />
      <el-table-column prop="workOrderNo" label="工单号" width="180" />
      <el-table-column prop="orderNo" label="订单号" width="180" />
      <el-table-column prop="itemId" label="物料ID" width="100" />
      <el-table-column prop="planQty" label="计划数量" width="100" />
      <el-table-column prop="unit" label="单位" width="80" />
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
      <el-table-column prop="createTime" label="创建时间" width="180" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该工单吗？" @confirm="handleDelete(row.workOrderId!)">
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
      :title="isEdit ? '编辑工单' : '新增工单'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="工单号" prop="workOrderNo">
          <el-input v-model="form.workOrderNo" placeholder="请输入工单号" />
        </el-form-item>
        <el-form-item label="订单号" prop="orderNo">
          <el-input v-model="form.orderNo" placeholder="请输入订单号" />
        </el-form-item>
        <el-form-item label="物料ID" prop="itemId">
          <el-input-number v-model="form.itemId" :min="1" placeholder="请输入物料ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划数量" prop="planQty">
          <el-input-number v-model="form.planQty" :min="1" placeholder="请输入计划数量" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单位" prop="unit">
          <el-input v-model="form.unit" placeholder="请输入单位" />
        </el-form-item>
        <el-form-item label="派工单元" prop="workUnitId">
          <el-input-number v-model="form.workUnitId" :min="1" placeholder="请输入派工单元ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="工艺路线" prop="routeId">
          <el-input-number v-model="form.routeId" :min="1" placeholder="请输入工艺路线ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option label="已创建" value="0" />
            <el-option label="已下达" value="4" />
            <el-option label="生产中" value="1" />
            <el-option label="已暂停" value="5" />
            <el-option label="已完工" value="2" />
            <el-option label="已关闭" value="3" />
            <el-option label="已取消" value="6" />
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
  orderNo: '',
  productName: ''
})

const form = reactive<ProWorkOrder>({
  workOrderNo: '',
  orderNo: '',
  itemId: undefined,
  planQty: 1,
  unit: '',
  planStartTime: '',
  planEndTime: '',
  workUnitId: undefined,
  routeId: undefined,
  status: '0'
})

const rules: FormRules = {
  workOrderNo: [{ required: true, message: '请输入工单号', trigger: 'blur' }],
  itemId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  planQty: [{ required: true, message: '请输入计划数量', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

function statusTagType(status: string): 'info' | 'warning' | 'success' | 'danger' | '' {
  const map: Record<string, 'info' | 'warning' | 'success' | 'danger' | ''> = {
    '0': 'info',     // 已创建
    '1': '',         // 生产中
    '2': 'success',  // 已完工
    '3': '',         // 已关闭
    '4': 'warning',  // 已下达
    '5': 'warning',  // 已暂停
    '6': 'danger'    // 已取消
  }
  return map[status] || 'info'
}

function statusLabel(status: string): string {
  const map: Record<string, string> = {
    '0': '已创建', '1': '生产中', '2': '已完工',
    '3': '已关闭', '4': '已下达', '5': '已暂停', '6': '已取消'
  }
  return map[status] || '未知'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getProWorkOrderList({ page: query.page, size: query.size, ...searchForm })
    tableData.value = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.orderNo = ''
  searchForm.productName = ''
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetForm() {
  form.workOrderNo = ''
  form.orderNo = ''
  form.itemId = undefined
  form.planQty = 1
  form.unit = ''
  form.planStartTime = ''
  form.planEndTime = ''
  form.workUnitId = undefined
  form.routeId = undefined
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: ProWorkOrder) {
  isEdit.value = true
  editId.value = row.workOrderId
  form.workOrderNo = row.workOrderNo
  form.orderNo = row.orderNo
  form.itemId = row.itemId
  form.planQty = row.planQty
  form.unit = row.unit
  form.planStartTime = row.planStartTime || ''
  form.planEndTime = row.planEndTime || ''
  form.workUnitId = row.workUnitId
  form.routeId = row.routeId
  form.status = row.status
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
