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
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="docId" label="ID" width="80" />
      <el-table-column prop="docNo" label="单据编号" width="160" />
      <!-- docType 数据库 CHAR(1): I=入库 O=出库 T=移库 -->
      <el-table-column prop="docType" label="单据类型" width="120">
        <template #default="{ row }">
          <el-tag
            :type="row.docType === 'I' ? 'success' : row.docType === 'O' ? 'warning' : 'info'"
            size="small"
          >
            {{ docTypeLabel(row.docType) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="relatedOrderNo" label="关联订单号" width="160" />
      <!-- status 是单据业务状态，不是启用/禁用: 0=草稿 1=已提交 2=已审核 3=已作废 -->
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stockDocStatusTagType(row.status)" size="small">
            {{ stockDocStatusLabel(row.status) }}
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
      :title="isEdit ? '编辑库存单据' : '新增库存单据'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="单据编号" prop="docNo">
          <el-input v-model="form.docNo" placeholder="请输入单据编号" />
        </el-form-item>
        <!-- docType 数据库 CHAR(1): I=入库 O=出库 T=移库，提交编码值 -->
        <el-form-item label="单据类型" prop="docType">
          <el-select v-model="form.docType" placeholder="请选择单据类型" style="width: 100%">
            <el-option label="入库 (I)" value="I" />
            <el-option label="出库 (O)" value="O" />
            <el-option label="移库 (T)" value="T" />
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
        <!-- status 单据业务状态: 0=草稿 1=已提交 2=已审核 3=已作废 -->
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option label="草稿" value="0" />
            <el-option label="已提交" value="1" />
            <el-option label="已审核" value="2" />
            <el-option label="已作废" value="3" />
          </el-select>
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

/** 单据类型编码 → 中文 */
function docTypeLabel(code: string): string {
  const map: Record<string, string> = { I: '入库', O: '出库', T: '移库' }
  return map[code] || code || '-'
}

/** wms-stock-doc 的 status 是单据业务状态，不是启用/禁用
 *  0=草稿 1=已提交 2=已审核 3=已作废 */
function stockDocStatusLabel(code: string): string {
  const map: Record<string, string> = { '0': '草稿', '1': '已提交', '2': '已审核', '3': '已作废' }
  return map[code] || code || '-'
}

function stockDocStatusTagType(code: string): string {
  const map: Record<string, string> = { '0': 'info', '1': 'warning', '2': 'success', '3': 'danger' }
  return map[code] || 'info'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getWmsStockDocList({ page: query.page, size: query.size })
    // V2.3: 后端返回 PageResult，request 拦截器已解包 data
    const allData: WmsStockDoc[] = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
    // 前端本地筛选（仅作用于当前页；服务端筛选后续 V2.4 再做）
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
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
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
