<template>
  <PageContainer title="库位管理">
    <template #header>
      <el-button type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增库位
      </el-button>
    </template>

    <!-- 搜索栏（在当前已加载数据中筛选） -->
    <div class="search-bar">
      <el-input v-model="searchForm.locationCode" placeholder="位置编码（本地筛选）" clearable />
      <el-input v-model="searchForm.locationName" placeholder="位置名称（本地筛选）" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="locationId" label="ID" width="80" />
      <el-table-column prop="locationCode" label="位置编码" width="140" />
      <el-table-column prop="locationName" label="位置名称" width="160" />
      <el-table-column prop="locationType" label="位置类型" width="120">
        <template #default="{ row }">
          {{ locationTypeLabel(row.locationType) }}
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === '0' ? 'success' : 'danger'" size="small">
            {{ row.status === '0' ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="180" />
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该库位吗？" @confirm="handleDelete(row.locationId)">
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
      :title="isEdit ? '编辑库位' : '新增库位'"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="位置编码" prop="locationCode">
          <el-input v-model="form.locationCode" placeholder="请输入位置编码" />
        </el-form-item>
        <el-form-item label="位置名称" prop="locationName">
          <el-input v-model="form.locationName" placeholder="请输入位置名称" />
        </el-form-item>
        <!-- locationType 使用编码 W=仓库 A=库区 L=库位，提交和后端存储均为编码 -->
        <el-form-item label="位置类型" prop="locationType">
          <el-select v-model="form.locationType" placeholder="请选择位置类型" style="width: 100%">
            <el-option label="仓库 (W)" value="W" />
            <el-option label="库区 (A)" value="A" />
            <el-option label="库位 (L)" value="L" />
          </el-select>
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
import { getWmsLocationList, createWmsLocation, updateWmsLocation, deleteWmsLocation } from '@/api/wmsLocation'
import type { WmsLocation } from '@/types/api'

const tableData = ref<WmsLocation[]>([])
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
  locationCode: '',
  locationName: ''
})

const form = reactive<WmsLocation>({
  locationCode: '',
  locationName: '',
  locationType: '',
  status: '0'
})

/** 新增和编辑校验规则分开定义，支持后续差异化 */
function getFormRules(_isEdit: boolean): FormRules {
  return {
    locationCode: [{ required: true, message: '请输入位置编码', trigger: 'blur' }],
    locationName: [{ required: true, message: '请输入位置名称', trigger: 'blur' }],
    locationType: [{ required: true, message: '请输入位置类型', trigger: 'blur' }],
    status: [{ required: true, message: '请选择状态', trigger: 'change' }]
  }
}

const rules = ref<FormRules>(getFormRules(false))

/** 位置类型编码 → 中文 */
function locationTypeLabel(code: string): string {
  const map: Record<string, string> = { W: '仓库', A: '库区', L: '库位' }
  return map[code] || code || '-'
}

onMounted(() => {
  fetchList()
})

async function fetchList() {
  loading.value = true
  try {
    const res = await getWmsLocationList({ page: query.page, size: query.size })
    // V2.3: 后端返回 PageResult，request 拦截器已解包 data
    const allData: WmsLocation[] = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
    // 前端本地筛选（仅作用于当前页；服务端筛选后续 V2.4 再做）
    const code = searchForm.locationCode.trim().toLowerCase()
    const name = searchForm.locationName.trim().toLowerCase()
    tableData.value = allData.filter(item => {
      const matchCode = !code || (item.locationCode || '').toLowerCase().includes(code)
      const matchName = !name || (item.locationName || '').toLowerCase().includes(name)
      return matchCode && matchName
    })
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function resetSearch() {
  searchForm.locationCode = ''
  searchForm.locationName = ''
  query.page = 1
  fetchList()
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetForm() {
  form.locationCode = ''
  form.locationName = ''
  form.locationType = ''
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  rules.value = getFormRules(false)
  dialogVisible.value = true
}

function handleEdit(row: WmsLocation) {
  isEdit.value = true
  editId.value = row.locationId
  form.locationCode = row.locationCode
  form.locationName = row.locationName
  form.locationType = row.locationType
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
      await updateWmsLocation(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createWmsLocation({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteWmsLocation(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}
</script>
