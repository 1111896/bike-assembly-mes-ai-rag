<template>
  <PageContainer title="库存单据">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增库存单据
      </el-button>
    </template>

    <!-- 搜索栏（在当前已加载数据中筛选） -->
    <div class="search-bar">
      <el-input v-model="searchForm.docNo" placeholder="单据编号（本地筛选）" clearable />
      <el-input v-model="searchForm.docType" placeholder="单据类型（本地筛选）" clearable />
      <el-button type="primary" @click="fetchList">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="docId" label="ID" width="80" />
      <el-table-column prop="docNo" label="单据编号" width="160" />
      <el-table-column prop="docType" label="单据类型" width="120">
        <template #default="{ row }">
          <el-tag
            :type="row.docType === '入库单' ? 'success' : row.docType === '出库单' ? 'warning' : 'info'"
            size="small"
          >
            {{ row.docType || '-' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="relatedOrderNo" label="关联订单号" width="160" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="detailsJson" label="明细 JSON" min-width="200">
        <template #default="{ row }">
          <el-tooltip :content="row.detailsJson" placement="top" :show-after="500">
            <span class="text-ellipsis">{{ row.detailsJson }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="180" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该库存单据吗？" @confirm="handleDelete(row.docId)">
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
      :title="isEdit ? '编辑库存单据' : '新增库存单据'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="单据编号" prop="docNo">
          <el-input v-model="form.docNo" placeholder="请输入单据编号" />
        </el-form-item>
        <el-form-item label="单据类型" prop="docType">
          <el-select v-model="form.docType" placeholder="请选择单据类型" style="width: 100%">
            <el-option label="入库单" value="入库单" />
            <el-option label="出库单" value="出库单" />
            <el-option label="调拨单" value="调拨单" />
            <el-option label="盘点单" value="盘点单" />
            <el-option label="退货单" value="退货单" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联订单号" prop="relatedOrderNo">
          <el-input v-model="form.relatedOrderNo" placeholder="请输入关联订单号" />
        </el-form-item>
        <el-form-item label="明细 JSON" prop="detailsJson">
          <el-input
            v-model="form.detailsJson"
            type="textarea"
            :rows="5"
            placeholder='请输入库存明细 JSON，如 [{"itemCode":"M001","qty":10}]'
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
import { getWmsStockDocList, createWmsStockDoc, updateWmsStockDoc, deleteWmsStockDoc } from '@/api/wmsStockDoc'
import type { WmsStockDoc } from '@/types/api'

const tableData = ref<WmsStockDoc[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const searchForm = reactive({
  docNo: '',
  docType: ''
})

const form = reactive<WmsStockDoc>({
  docNo: '',
  docType: '',
  relatedOrderNo: '',
  status: '0',
  detailsJson: ''
})

/** 新增和编辑校验规则分开定义，支持后续差异化 */
function getFormRules(_isEdit: boolean): FormRules {
  return {
    docNo: [{ required: true, message: '请输入单据编号', trigger: 'blur' }],
    docType: [{ required: true, message: '请选择单据类型', trigger: 'change' }],
    relatedOrderNo: [{ required: true, message: '请输入关联订单号', trigger: 'blur' }],
    detailsJson: [{ required: true, message: '请输入明细 JSON', trigger: 'blur' }],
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
    const res = await getWmsStockDocList()
    const allData: WmsStockDoc[] = Array.isArray(res) ? res : (res?.records || [])
    // 前端本地筛选（后端 list() 暂无筛选参数）
    const no = searchForm.docNo.trim().toLowerCase()
    const type = searchForm.docType.trim().toLowerCase()
    tableData.value = allData.filter(item => {
      const matchNo = !no || (item.docNo || '').toLowerCase().includes(no)
      const matchType = !type || (item.docType || '').toLowerCase().includes(type)
      return matchNo && matchType
    })
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.docNo = ''
  searchForm.docType = ''
  fetchList()
}

function resetForm() {
  form.docNo = ''
  form.docType = ''
  form.relatedOrderNo = ''
  form.status = '0'
  form.detailsJson = ''
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  rules.value = getFormRules(false)
  dialogVisible.value = true
}

function handleEdit(row: WmsStockDoc) {
  isEdit.value = true
  editId.value = row.docId
  form.docNo = row.docNo
  form.docType = row.docType
  form.relatedOrderNo = row.relatedOrderNo
  form.status = row.status
  form.detailsJson = row.detailsJson
  rules.value = getFormRules(true)
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await updateWmsStockDoc(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createWmsStockDoc({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteWmsStockDoc(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
