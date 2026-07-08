<template>
  <PageContainer title="设备台账">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增设备
      </el-button>
    </template>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input v-model="searchForm.equipmentCode" placeholder="设备编码" clearable />
      <el-input v-model="searchForm.equipmentName" placeholder="设备名称" clearable />
      <el-button type="primary" @click="fetchList">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="equipmentId" label="ID" width="80" />
      <el-table-column prop="equipmentCode" label="设备编码" width="140" />
      <el-table-column prop="equipmentName" label="设备名称" width="140" />
      <el-table-column prop="equipmentModel" label="型号" width="120" />
      <el-table-column prop="equipmentType" label="设备类型" width="120" />
      <el-table-column prop="department" label="所属部门" width="120" />
      <el-table-column prop="location" label="安装位置" width="140" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="purchaseDate" label="购置日期" width="120" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该设备吗？" @confirm="handleDelete(row.equipmentId)">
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
      :title="isEdit ? '编辑设备' : '新增设备'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="设备编码" prop="equipmentCode">
          <el-input v-model="form.equipmentCode" placeholder="请输入设备编码" />
        </el-form-item>
        <el-form-item label="设备名称" prop="equipmentName">
          <el-input v-model="form.equipmentName" placeholder="请输入设备名称" />
        </el-form-item>
        <el-form-item label="型号" prop="equipmentModel">
          <el-input v-model="form.equipmentModel" placeholder="请输入型号" />
        </el-form-item>
        <el-form-item label="设备类型" prop="equipmentType">
          <el-select v-model="form.equipmentType" placeholder="请选择设备类型" style="width: 100%">
            <el-option label="装配线" value="ASSEMBLY_LINE" />
            <el-option label="检测设备" value="INSPECTION" />
            <el-option label="搬运设备" value="TRANSPORT" />
            <el-option label="工具" value="TOOL" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属部门" prop="department">
          <el-input v-model="form.department" placeholder="请输入所属部门" />
        </el-form-item>
        <el-form-item label="安装位置" prop="location">
          <el-input v-model="form.location" placeholder="请输入安装位置" />
        </el-form-item>
        <el-form-item label="购置日期" prop="purchaseDate">
          <el-date-picker
            v-model="form.purchaseDate"
            type="date"
            placeholder="请选择购置日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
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
import { getBaseEquipmentList, createBaseEquipment, updateBaseEquipment, deleteBaseEquipment } from '@/api/baseEquipment'
import type { BaseEquipment } from '@/types/api'

const tableData = ref<BaseEquipment[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const searchForm = reactive({
  equipmentCode: '',
  equipmentName: ''
})

const form = reactive<BaseEquipment>({
  equipmentCode: '',
  equipmentName: '',
  equipmentModel: '',
  equipmentType: '',
  department: '',
  location: '',
  purchaseDate: '',
  status: '0'
})

const rules: FormRules = {
  equipmentCode: [{ required: true, message: '请输入设备编码', trigger: 'blur' }],
  equipmentName: [{ required: true, message: '请输入设备名称', trigger: 'blur' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getBaseEquipmentList(searchForm)
    tableData.value = Array.isArray(res) ? res : (res?.records || [])
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.equipmentCode = ''
  searchForm.equipmentName = ''
  fetchList()
}

function resetForm() {
  form.equipmentCode = ''
  form.equipmentName = ''
  form.equipmentModel = ''
  form.equipmentType = ''
  form.department = ''
  form.location = ''
  form.purchaseDate = ''
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: BaseEquipment) {
  isEdit.value = true
  editId.value = row.equipmentId
  form.equipmentCode = row.equipmentCode
  form.equipmentName = row.equipmentName
  form.equipmentModel = row.equipmentModel
  form.equipmentType = row.equipmentType
  form.department = row.department
  form.location = row.location
  form.purchaseDate = row.purchaseDate || ''
  form.status = row.status
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateBaseEquipment(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createBaseEquipment({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteBaseEquipment(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
