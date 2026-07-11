<template>
  <PageContainer title="设备维修工单">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增维修工单
      </el-button>
    </template>

    <!-- 搜索栏（在当前已加载数据中筛选） -->
    <div class="search-bar">
      <el-input v-model="searchForm.reportUser" placeholder="报修人（本地筛选）" clearable />
      <el-input v-model="searchForm.status" placeholder="状态（本地筛选）" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="repairId" label="ID" width="80" />
      <el-table-column prop="equipmentId" label="设备 ID" width="100" />
      <el-table-column prop="faultDesc" label="故障描述" min-width="180">
        <template #default="{ row }">
          <el-tooltip :content="row.faultDesc" placement="top" :show-after="500">
            <span class="text-ellipsis">{{ row.faultDesc }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column prop="reportUser" label="报修人" width="120" />
      <el-table-column prop="reportTime" label="报修时间" width="180" />
      <el-table-column prop="repairUser" label="维修人" width="120">
        <template #default="{ row }">
          <span :style="{ color: row.repairUser ? '' : '#909399' }">
            {{ row.repairUser || '待分派' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="finishTime" label="完成时间" width="180">
        <template #default="{ row }">
          <span :style="{ color: row.finishTime ? '' : '#909399' }">
            {{ row.finishTime || '未完成' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="resultDesc" label="维修结果" min-width="160">
        <template #default="{ row }">
          <el-tooltip :content="row.resultDesc" placement="top" :show-after="500">
            <span class="text-ellipsis">{{ row.resultDesc || '-' }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该维修工单吗？" @confirm="handleDelete(row.repairId)">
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
      :title="isEdit ? '编辑维修工单' : '新增维修工单'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="设备 ID" prop="equipmentId">
          <el-input-number
            v-model="form.equipmentId"
            :min="1"
            placeholder="请输入设备 ID"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="故障描述" prop="faultDesc">
          <el-input
            v-model="form.faultDesc"
            type="textarea"
            :rows="3"
            placeholder="请输入故障描述"
          />
        </el-form-item>
        <el-form-item label="报修人" prop="reportUser">
          <el-input v-model="form.reportUser" placeholder="请输入报修人" />
        </el-form-item>
        <el-form-item label="报修时间" prop="reportTime">
          <el-date-picker
            v-model="form.reportTime"
            type="datetime"
            placeholder="请选择报修时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="维修人" prop="repairUser">
          <el-input v-model="form.repairUser" placeholder="请输入维修人（选填）" />
        </el-form-item>
        <el-form-item label="完成时间" prop="finishTime">
          <el-date-picker
            v-model="form.finishTime"
            type="datetime"
            placeholder="请选择完成时间（选填）"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="维修结果" prop="resultDesc">
          <el-input
            v-model="form.resultDesc"
            type="textarea"
            :rows="2"
            placeholder="请输入维修结果（选填）"
          />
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
import { getEqmRepairOrderList, createEqmRepairOrder, updateEqmRepairOrder, deleteEqmRepairOrder } from '@/api/eqmRepairOrder'
import type { EqmRepairOrder } from '@/types/api'

const tableData = ref<EqmRepairOrder[]>([])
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
  reportUser: '',
  status: ''
})

const form = reactive<EqmRepairOrder>({
  equipmentId: undefined,
  faultDesc: '',
  reportUser: '',
  reportTime: '',
  repairUser: '',
  finishTime: '',
  status: '0',
  resultDesc: ''
})

/** 新增和编辑校验规则分开定义，支持后续差异化 */
function getFormRules(_isEdit: boolean): FormRules {
  return {
    equipmentId: [{ required: true, message: '请输入设备 ID', trigger: 'change' }],
    faultDesc: [{ required: true, message: '请输入故障描述', trigger: 'blur' }],
    reportUser: [{ required: true, message: '请输入报修人', trigger: 'blur' }],
    reportTime: [{ required: true, message: '请选择报修时间', trigger: 'change' }],
    // repairUser: 新增和编辑都选填（DB VARCHAR(64) NULL，可能尚未指派维修人）
    // finishTime: 新增和编辑都选填（DB DATETIME NULL，维修可能尚未完成）
    // resultDesc: 新增和编辑都选填（DB VARCHAR(255) NULL，维修可能尚未完成）
    status: [{ required: true, message: '请选择状态', trigger: 'change' }]
  }
}

const rules = ref<FormRules>(getFormRules(false))

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getEqmRepairOrderList({ page: query.page, size: query.size })
    const allData: EqmRepairOrder[] = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
    // 前端本地筛选（仅作用于当前页；服务端筛选后续 V2.4 再做）
    const user = searchForm.reportUser.trim().toLowerCase()
    const st = searchForm.status.trim().toLowerCase()
    tableData.value = allData.filter(item => {
      const matchUser = !user || (item.reportUser || '').toLowerCase().includes(user)
      const matchStatus = !st || (item.status || '').toLowerCase().includes(st)
      return matchUser && matchStatus
    })
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.reportUser = ''
  searchForm.status = ''
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetForm() {
  form.equipmentId = undefined
  form.faultDesc = ''
  form.reportUser = ''
  form.reportTime = ''
  form.repairUser = ''
  form.finishTime = ''
  form.status = '0'
  form.resultDesc = ''
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  rules.value = getFormRules(false)
  dialogVisible.value = true
}

function handleEdit(row: EqmRepairOrder) {
  isEdit.value = true
  editId.value = row.repairId
  form.equipmentId = row.equipmentId
  form.faultDesc = row.faultDesc
  form.reportUser = row.reportUser
  form.reportTime = row.reportTime || ''
  form.repairUser = row.repairUser || ''
  form.finishTime = row.finishTime || ''
  form.status = row.status
  form.resultDesc = row.resultDesc || ''
  rules.value = getFormRules(true)
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateEqmRepairOrder(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createEqmRepairOrder({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteEqmRepairOrder(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
