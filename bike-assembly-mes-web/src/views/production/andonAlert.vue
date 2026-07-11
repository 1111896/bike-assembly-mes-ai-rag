<template>
  <PageContainer title="安灯告警管理">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增安灯告警记录
      </el-button>
    </template>

    <!-- 搜索栏（在当前已加载数据中筛选） -->
    <div class="search-bar">
      <el-input v-model="searchForm.alertType" placeholder="告警类型（本地筛选）" clearable />
      <el-input v-model="searchForm.alertLevel" placeholder="告警等级（本地筛选）" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="alertId" label="ID" width="80" />
      <el-table-column prop="alertNo" label="告警编号" width="160" />
      <el-table-column prop="workOrderId" label="工单 ID" width="100">
        <template #default="{ row }">
          <span :style="{ color: row.workOrderId ? '' : '#909399' }">
            {{ row.workOrderId ?? '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="unitId" label="生产单元 ID" width="120">
        <template #default="{ row }">
          <span :style="{ color: row.unitId ? '' : '#909399' }">
            {{ row.unitId ?? '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="equipmentId" label="设备 ID" width="100">
        <template #default="{ row }">
          <span :style="{ color: row.equipmentId ? '' : '#909399' }">
            {{ row.equipmentId ?? '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="alertType" label="告警类型" width="140" />
      <el-table-column prop="alertLevel" label="告警等级" width="100">
        <template #default="{ row }">
          <el-tag
            :type="
              row.alertLevel === '严重' ? 'danger' :
              row.alertLevel === '重要' ? 'warning' :
              row.alertLevel === '一般' ? 'info' : ''
            "
            size="small"
          >
            {{ row.alertLevel }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'danger' : 'success'" size="small">
            {{ row.status === '0' ? '未处理' : '已处理' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="告警时间" width="180" />
      <el-table-column prop="handleTime" label="处理时间" width="180">
        <template #default="{ row }">
          <span :style="{ color: row.handleTime ? '' : '#909399' }">
            {{ row.handleTime || '未处理' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该安灯告警记录吗？" @confirm="handleDelete(row.alertId)">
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
      :title="isEdit ? '编辑安灯告警记录' : '新增安灯告警记录'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="告警编号" prop="alertNo">
          <el-input v-model="form.alertNo" placeholder="请输入告警编号" />
        </el-form-item>
        <el-form-item label="工单 ID" prop="workOrderId">
          <el-input-number
            v-model="form.workOrderId"
            :min="1"
            placeholder="请输入工单 ID（选填）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="生产单元 ID" prop="unitId">
          <el-input-number
            v-model="form.unitId"
            :min="1"
            placeholder="请输入生产单元 ID（选填）"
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
        <el-form-item label="告警类型" prop="alertType">
          <el-select v-model="form.alertType" placeholder="请选择告警类型" style="width: 100%">
            <el-option label="物料短缺" value="物料短缺" />
            <el-option label="设备异常" value="设备异常" />
            <el-option label="质量异常" value="质量异常" />
            <el-option label="生产异常" value="生产异常" />
            <el-option label="安全告警" value="安全告警" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>
        <el-form-item label="告警等级" prop="alertLevel">
          <el-select v-model="form.alertLevel" placeholder="请选择告警等级" style="width: 100%">
            <el-option label="一般" value="一般" />
            <el-option label="重要" value="重要" />
            <el-option label="严重" value="严重" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="0">未处理</el-radio>
            <el-radio value="1">已处理</el-radio>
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
import { getAndonAlertList, createAndonAlert, updateAndonAlert, deleteAndonAlert } from '@/api/andonAlert'
import type { AndonAlert } from '@/types/api'

const tableData = ref<AndonAlert[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const searchForm = reactive({
  alertType: '',
  alertLevel: ''
})
const query = reactive({ page: 1, size: 15 })
const total = ref(0)

const form = reactive<AndonAlert>({
  alertNo: '',
  workOrderId: undefined,
  unitId: undefined,
  equipmentId: undefined,
  alertType: '',
  alertLevel: '一般',
  status: '0'
})

/** 新增和编辑校验规则分开定义，支持后续差异化 */
function getFormRules(_isEdit: boolean): FormRules {
  return {
    alertNo: [{ required: true, message: '请输入告警编号', trigger: 'blur' }],
    // workOrderId: 新增和编辑都选填（DB BIGINT NULL）
    // unitId: 新增和编辑都选填（DB BIGINT NULL）
    // equipmentId: 新增和编辑都选填（DB BIGINT NULL）
    alertType: [{ required: true, message: '请选择告警类型', trigger: 'change' }],
    alertLevel: [{ required: true, message: '请选择告警等级', trigger: 'change' }],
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
    const res = await getAndonAlertList({ page: query.page, size: query.size })
    total.value = res?.total ?? 0
    const allData: AndonAlert[] = Array.isArray(res) ? res : (res?.records || [])
    // 前端本地筛选（后端 list() 暂无筛选参数）
    const type = searchForm.alertType.trim().toLowerCase()
    const level = searchForm.alertLevel.trim().toLowerCase()
    tableData.value = allData.filter(item => {
      const matchType = !type || (item.alertType || '').toLowerCase().includes(type)
      const matchLevel = !level || (item.alertLevel || '').toLowerCase().includes(level)
      return matchType && matchLevel
    })
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}


function handleSearch() {
  query.page = 1
  fetchList()
}

function resetSearch() {
    query.page = 1
  searchForm.alertType = ''
  searchForm.alertLevel = ''
  fetchList()
}

function resetForm() {
  form.alertNo = ''
  form.workOrderId = undefined
  form.unitId = undefined
  form.equipmentId = undefined
  form.alertType = ''
  form.alertLevel = '一般'
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  rules.value = getFormRules(false)
  dialogVisible.value = true
}

function handleEdit(row: AndonAlert) {
  isEdit.value = true
  editId.value = row.alertId
  form.alertNo = row.alertNo
  form.workOrderId = row.workOrderId
  form.unitId = row.unitId
  form.equipmentId = row.equipmentId
  form.alertType = row.alertType
  form.alertLevel = row.alertLevel
  form.status = row.status
  rules.value = getFormRules(true)
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateAndonAlert(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createAndonAlert({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteAndonAlert(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
