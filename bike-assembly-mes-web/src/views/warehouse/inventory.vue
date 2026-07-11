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
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="inventoryId" label="ID" width="80" />
      <el-table-column prop="itemId" label="物料ID" width="100" />
      <el-table-column prop="locationId" label="库位ID" width="100" />
      <el-table-column prop="qty" label="库存数量" width="100" />
      <el-table-column prop="lockedQty" label="锁定数量" width="100" />
      <el-table-column prop="batchNo" label="批次号" width="140" />
      <el-table-column prop="updateTime" label="更新时间" width="180" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该库存记录吗？" @confirm="handleDelete(row.inventoryId!)">
            <template #reference>
              <el-button type="danger" link size="small">删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

    <!-- V2.2 分页 -->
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
      :title="isEdit ? '编辑库存' : '新增库存'"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="物料ID" prop="itemId">
          <el-input-number v-model="form.itemId" :min="1" placeholder="请输入物料ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="库位ID" prop="locationId">
          <el-input-number v-model="form.locationId" :min="1" placeholder="请输入库位ID" style="width: 100%" />
        </el-form-item>
        <el-form-item label="库存数量" prop="qty">
          <el-input-number v-model="form.qty" :min="0" placeholder="请输入库存数量" style="width: 100%" />
        </el-form-item>
        <el-form-item label="锁定数量" prop="lockedQty">
          <el-input-number v-model="form.lockedQty" :min="0" placeholder="请输入锁定数量" style="width: 100%" />
        </el-form-item>
        <el-form-item label="批次号" prop="batchNo">
          <el-input v-model="form.batchNo" placeholder="请输入批次号" />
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
import { getWmsInventoryList, createWmsInventory, updateWmsInventory, deleteWmsInventory } from '@/api/wmsInventory'
import type { WmsInventory } from '@/types/api'

const tableData = ref<WmsInventory[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()
const total = ref(0)

const query = reactive({
  page: 1,
  size: 15
})

const searchForm = reactive({
  itemCode: '',
  itemName: '',
  warehouseName: ''
})

const form = reactive<WmsInventory>({
  itemId: undefined,
  locationId: undefined,
  qty: 0,
  lockedQty: 0,
  batchNo: ''
})

const rules: FormRules = {
  itemId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  locationId: [{ required: true, message: '请选择库位', trigger: 'change' }],
  qty: [{ required: true, message: '请输入库存数量', trigger: 'change' }]
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getWmsInventoryList({
      itemCode: searchForm.itemCode || undefined,
      itemName: searchForm.itemName || undefined,
      warehouseName: searchForm.warehouseName || undefined,
      page: query.page,
      size: query.size
    })
    // V2.2: 后端返回 PageResult 包裹在 data 中
    const data = res?.data || res
    tableData.value = Array.isArray(data?.records) ? data.records : []
    total.value = data?.total ?? 0
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetSearch() {
  searchForm.itemCode = ''
  searchForm.itemName = ''
  searchForm.warehouseName = ''
  handleSearch()
}

function resetForm() {
  form.itemId = undefined
  form.locationId = undefined
  form.qty = 0
  form.lockedQty = 0
  form.batchNo = ''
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
  form.itemId = row.itemId
  form.locationId = row.locationId
  form.qty = row.qty
  form.lockedQty = row.lockedQty
  form.batchNo = row.batchNo
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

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
