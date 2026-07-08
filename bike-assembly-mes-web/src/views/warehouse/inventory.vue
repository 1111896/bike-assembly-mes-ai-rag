<template>
  <PageContainer title="库存管理">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增库存记录
      </el-button>
    </template>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input v-model="searchForm.itemCode" placeholder="物料编码" clearable />
      <el-input v-model="searchForm.itemName" placeholder="物料名称" clearable />
      <el-input v-model="searchForm.warehouseName" placeholder="仓库名称" clearable />
      <el-button type="primary" @click="fetchList">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="inventoryId" label="ID" width="80" />
      <el-table-column prop="itemCode" label="物料编码" width="140" />
      <el-table-column prop="itemName" label="物料名称" width="140" />
      <el-table-column prop="warehouseCode" label="仓库编码" width="140" />
      <el-table-column prop="warehouseName" label="仓库名称" width="140" />
      <el-table-column prop="quantity" label="库存数量" width="100" />
      <el-table-column prop="lockedQuantity" label="锁定数量" width="100" />
      <el-table-column prop="availableQuantity" label="可用数量" width="100">
        <template #default="{ row }">
          <span :style="{ color: row.availableQuantity < 0 ? 'red' : '#67C23A', fontWeight: 'bold' }">
            {{ row.availableQuantity }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="unit" label="单位" width="80" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="updateTime" label="更新时间" width="180" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该库存记录吗？" @confirm="handleDelete(row.inventoryId)">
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
      :title="isEdit ? '编辑库存' : '新增库存'"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="物料编码" prop="itemCode">
          <el-input v-model="form.itemCode" placeholder="请输入物料编码" />
        </el-form-item>
        <el-form-item label="物料名称" prop="itemName">
          <el-input v-model="form.itemName" placeholder="请输入物料名称" />
        </el-form-item>
        <el-form-item label="仓库编码" prop="warehouseCode">
          <el-input v-model="form.warehouseCode" placeholder="请输入仓库编码" />
        </el-form-item>
        <el-form-item label="仓库名称" prop="warehouseName">
          <el-input v-model="form.warehouseName" placeholder="请输入仓库名称" />
        </el-form-item>
        <el-form-item label="库存数量" prop="quantity">
          <el-input-number v-model="form.quantity" :min="0" placeholder="请输入库存数量" style="width: 100%" />
        </el-form-item>
        <el-form-item label="锁定数量" prop="lockedQuantity">
          <el-input-number v-model="form.lockedQuantity" :min="0" placeholder="请输入锁定数量" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单位" prop="unit">
          <el-input v-model="form.unit" placeholder="请输入单位" />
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
import { reactive, ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import { getWmsInventoryList, createWmsInventory, updateWmsInventory, deleteWmsInventory } from '@/api/wmsInventory'
import type { WmsInventory } from '@/types/api'

const tableData = ref<WmsInventory[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const searchForm = reactive({
  itemCode: '',
  itemName: '',
  warehouseName: ''
})

const form = reactive<WmsInventory>({
  itemCode: '',
  itemName: '',
  warehouseCode: '',
  warehouseName: '',
  quantity: 0,
  lockedQuantity: 0,
  availableQuantity: 0,
  unit: '',
  status: '0'
})

// 自动计算可用数量
const computedAvailable = computed(() => form.quantity - form.lockedQuantity)

const rules: FormRules = {
  itemCode: [{ required: true, message: '请输入物料编码', trigger: 'blur' }],
  itemName: [{ required: true, message: '请输入物料名称', trigger: 'blur' }],
  warehouseCode: [{ required: true, message: '请输入仓库编码', trigger: 'blur' }],
  warehouseName: [{ required: true, message: '请输入仓库名称', trigger: 'blur' }],
  quantity: [{ required: true, message: '请输入库存数量', trigger: 'change' }],
  unit: [{ required: true, message: '请输入单位', trigger: 'blur' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getWmsInventoryList(searchForm)
    tableData.value = Array.isArray(res) ? res : (res?.records || [])
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.itemCode = ''
  searchForm.itemName = ''
  searchForm.warehouseName = ''
  fetchList()
}

function resetForm() {
  form.itemCode = ''
  form.itemName = ''
  form.warehouseCode = ''
  form.warehouseName = ''
  form.quantity = 0
  form.lockedQuantity = 0
  form.availableQuantity = 0
  form.unit = ''
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: WmsInventory) {
  isEdit.value = true
  editId.value = row.inventoryId
  form.itemCode = row.itemCode
  form.itemName = row.itemName
  form.warehouseCode = row.warehouseCode
  form.warehouseName = row.warehouseName
  form.quantity = row.quantity
  form.lockedQuantity = row.lockedQuantity
  form.availableQuantity = row.availableQuantity
  form.unit = row.unit
  form.status = row.status
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  // 提交前设置可用数量
  form.availableQuantity = computedAvailable.value

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateWmsInventory(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createWmsInventory({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteWmsInventory(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
