<template>
  <PageContainer title="BOM 管理" description="维护产品物料清单，并追溯装配关系">
    <template #header>
      <el-button v-permission="'admin:bom:manage'" @click="openImport">
        <el-icon><Upload /></el-icon> Excel 导入
      </el-button>
      <el-button v-permission="'admin:bom:manage'" type="primary" @click="handleAdd">
        <el-icon><Plus /></el-icon> 新增 BOM
      </el-button>
    </template>

    <el-tabs v-model="activeSection" class="bom-tabs">
      <el-tab-pane label="物料清单" name="list">
    <!-- 搜索栏（在当前已加载数据中筛选） -->
    <div class="search-bar bom-search">
      <el-input v-model="searchForm.bomCode" placeholder="BOM 编码（本地筛选）" clearable />
      <el-input v-model="searchForm.version" placeholder="版本（本地筛选）" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="bomId" label="ID" width="80" />
      <el-table-column prop="itemId" label="物料 ID" width="100" />
      <el-table-column prop="bomCode" label="BOM 编码" width="140" />
      <el-table-column prop="version" label="版本" width="100" />
      <el-table-column prop="detailsJson" label="子件明细 JSON" min-width="200">
        <template #default="{ row }">
          <el-tooltip :content="row.detailsJson" placement="top" :show-after="500">
            <span class="text-ellipsis">{{ row.detailsJson }}</span>
          </el-tooltip>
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
          <el-button v-permission="'admin:bom:manage'" type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
          <el-popconfirm title="确定删除该 BOM 吗？" @confirm="handleDelete(row.bomId)">
            <template #reference>
              <el-button v-permission="'admin:bom:manage'" type="danger" link size="small">删除</el-button>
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
      </el-tab-pane>
      <el-tab-pane label="MES 业务关系" name="graph">
        <MesGraphExplorer />
      </el-tab-pane>
    </el-tabs>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑 BOM' : '新增 BOM'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="物料 ID" prop="itemId">
          <el-input-number
            v-model="form.itemId"
            :min="1"
            placeholder="请输入成品物料 ID"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="BOM 编码" prop="bomCode">
          <el-input v-model="form.bomCode" placeholder="请输入 BOM 编码" />
        </el-form-item>
        <el-form-item label="版本" prop="version">
          <el-input v-model="form.version" placeholder="请输入版本，如 V1.0" />
        </el-form-item>
        <el-form-item label="子件明细 JSON" prop="detailsJson">
          <el-input
            v-model="form.detailsJson"
            type="textarea"
            :rows="5"
            placeholder='请输入子件明细 JSON，如 [{"itemId":1,"qty":2}]'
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

    <el-dialog v-model="importVisible" title="导入 BOM Excel" width="min(820px, calc(100vw - 32px))" :close-on-click-modal="false" class="bom-import-dialog">
      <div class="import-guide">
        <span class="guide-icon"><el-icon><Document /></el-icon></span>
        <div><strong>先预览校验，再一次性导入</strong><p>支持 .xlsx / .xls，最多 500 行、5 MiB。确认时服务端会重新校验，存在错误则整批不写入。</p></div>
      </div>
      <label class="file-drop" :class="{ 'has-file': importFile, 'is-disabled': previewing || importing }" :aria-disabled="previewing || importing">
        <input ref="importInput" type="file" :disabled="previewing || importing" accept=".xlsx,.xls,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel" @change="handleImportFile" />
        <span class="drop-icon"><el-icon><UploadFilled /></el-icon></span>
        <strong>{{ importFile?.name || '选择 BOM Excel 文件' }}</strong>
        <span>{{ importFile ? formatFileSize(importFile.size) : '点击此处选择 .xlsx 或 .xls 文件' }}</span>
      </label>
      <div class="import-columns"><span>必需列</span><code>产品物料ID</code><code>BOM编码</code><code>版本</code><code>子件明细JSON</code><code>状态</code></div>
      <div class="import-actions">
        <el-button type="primary" :disabled="!importFile" :loading="previewing" @click="runPreview">预览校验</el-button>
        <el-button v-if="importFile" text @click="clearImport">移除文件</el-button>
        <span v-if="preview" class="preview-count">共 {{ preview.rowCount }} 行 · {{ preview.rows.length }} 行有效 · {{ preview.errors.length }} 项错误</span>
      </div>
      <template v-if="preview">
        <el-alert v-if="preview.errors.length" class="import-error-banner" :title="`${preview.errors.length} 项校验错误，请修正文件后重新预览`" type="error" show-icon :closable="false" />
        <el-table :data="previewRows" max-height="300" size="small" class="preview-table">
          <el-table-column prop="rowNumber" label="行号" width="72" />
          <el-table-column prop="bomCode" label="BOM 编码" min-width="130"><template #default="{ row }">{{ row.bomCode || '—' }}</template></el-table-column>
          <el-table-column prop="itemId" label="产品物料 ID" width="120"><template #default="{ row }">{{ row.itemId || '—' }}</template></el-table-column>
          <el-table-column prop="version" label="版本" width="90"><template #default="{ row }">{{ row.version || '—' }}</template></el-table-column>
          <el-table-column prop="componentCount" label="子件数" width="82"><template #default="{ row }">{{ row.componentCount ?? '—' }}</template></el-table-column>
          <el-table-column label="校验结果" min-width="200"><template #default="{ row }"><el-tag v-if="row.error" type="danger" size="small">{{ row.error }}</el-tag><el-tag v-else type="success" size="small">可导入</el-tag></template></el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!preview || preview.errors.length > 0 || preview.rows.length === 0" :loading="importing" @click="confirmImport">确认导入</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, Upload, UploadFilled } from '@element-plus/icons-vue'
import type { FormInstance, FormRules } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import MesGraphExplorer from './MesGraphExplorer.vue'
import { confirmBaseBomImport, getBaseBomList, previewBaseBomImport, createBaseBom, updateBaseBom, deleteBaseBom } from '@/api/baseBom'
import type { BomImportPreview, BomImportPreviewError } from '@/api/baseBom'
import type { BaseBom } from '@/types/api'

const tableData = ref<BaseBom[]>([])
const loading = ref(false)
const total = ref(0)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()
const activeSection = ref('list')
const importVisible = ref(false)
const importInput = ref<HTMLInputElement>()
const importFile = ref<File | null>(null)
const preview = ref<BomImportPreview | null>(null)
const previewing = ref(false)
const importing = ref(false)
let previewGeneration = 0
const previewRows = computed(() => {
  const valid = (preview.value?.rows || []).map(row => ({ ...row, error: '' }))
  const errors = (preview.value?.errors || []).map((error: BomImportPreviewError) => ({
    rowNumber: error.rowNumber || 0,
    itemId: null,
    bomCode: '',
    version: '',
    componentCount: null,
    error: error.rowNumber ? `第 ${error.rowNumber} 行：${error.message}` : error.message
  }))
  return [...valid, ...errors].sort((a, b) => a.rowNumber - b.rowNumber)
})

const query = reactive({
  page: 1,
  size: 15
})

const searchForm = reactive({
  bomCode: '',
  version: ''
})

const form = reactive<BaseBom>({
  itemId: undefined,
  bomCode: '',
  version: 'V1.0',
  detailsJson: '',
  status: '0'
})

/** 新增和编辑校验规则分开定义，支持后续差异化 */
function getFormRules(_isEdit: boolean): FormRules {
  return {
    itemId: [{ required: true, message: '请输入物料 ID', trigger: 'change' }],
    bomCode: [{ required: true, message: '请输入 BOM 编码', trigger: 'blur' }],
    version: [{ required: true, message: '请输入版本', trigger: 'blur' }],
    detailsJson: [{ required: true, message: '请输入子件明细 JSON', trigger: 'blur' }],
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
    const res = await getBaseBomList({ page: query.page, size: query.size })
    // V2.3: 后端返回 PageResult，request 拦截器已解包 data
    const allData: BaseBom[] = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
    // 前端本地筛选（仅作用于当前页；服务端筛选后续版本再做）
    const code = searchForm.bomCode.trim().toLowerCase()
    const ver = searchForm.version.trim().toLowerCase()
    tableData.value = allData.filter(item => {
      const matchCode = !code || (item.bomCode || '').toLowerCase().includes(code)
      const matchVer = !ver || (item.version || '').toLowerCase().includes(ver)
      return matchCode && matchVer
    })
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

function handleSearch() {
  query.page = 1
  fetchList()
}

function resetSearch() {
  searchForm.bomCode = ''
  searchForm.version = ''
  handleSearch()
}

function resetForm() {
  form.itemId = undefined
  form.bomCode = ''
  form.version = 'V1.0'
  form.detailsJson = ''
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  rules.value = getFormRules(false)
  dialogVisible.value = true
}

function handleEdit(row: BaseBom) {
  isEdit.value = true
  editId.value = row.bomId
  form.itemId = row.itemId
  form.bomCode = row.bomCode
  form.version = row.version
  form.detailsJson = row.detailsJson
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
      await updateBaseBom(editId.value, { ...form })
      ElMessage.success('编辑成功')
    } else {
      await createBaseBom({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteBaseBom(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}

function openImport() {
  clearImport()
  importVisible.value = true
}

function handleImportFile(event: Event) {
  if (previewing.value || importing.value) return
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  previewGeneration++
  importFile.value = file || null
  preview.value = null
}

function clearImport() {
  previewGeneration++
  importFile.value = null
  preview.value = null
  if (importInput.value) importInput.value.value = ''
}

function formatFileSize(size: number) {
  return size < 1024 * 1024 ? `${Math.max(1, Math.round(size / 1024))} KB` : `${(size / 1024 / 1024).toFixed(1)} MB`
}

async function runPreview() {
  const file = importFile.value
  if (!file) return
  const generation = ++previewGeneration
  previewing.value = true
  try {
    const result = await previewBaseBomImport(file)
    if (generation === previewGeneration && importFile.value === file) preview.value = result
  } finally {
    previewing.value = false
  }
}

async function confirmImport() {
  if (!importFile.value || !preview.value || preview.value.errors.length) return
  importing.value = true
  try {
    const imported = await confirmBaseBomImport(importFile.value)
    ElMessage.success(`已导入 ${imported} 条 BOM`)
    importVisible.value = false
    activeSection.value = 'list'
    query.page = 1
    await fetchList()
    clearImport()
  } finally {
    importing.value = false
  }
}
</script>

<style scoped>
.bom-tabs { min-width: 0; }
.bom-search { margin-top: 4px; background: #f6f8f6; }
.import-guide { display: flex; align-items: flex-start; gap: 12px; padding: 14px; border: 1px solid #dce8e2; border-radius: 8px; background: #f3f8f5; }
.guide-icon, .drop-icon { display: grid; flex: 0 0 auto; place-items: center; color: #287669; background: #e2f0ea; }
.guide-icon { width: 34px; height: 34px; border-radius: 8px; font-size: 17px; }
.import-guide strong { color: #263b34; font-size: 13px; }
.import-guide p { margin-top: 4px; color: #66766f; font-size: 12px; line-height: 1.65; }
.file-drop { display: flex; align-items: center; flex-direction: column; gap: 6px; min-height: 150px; justify-content: center; margin-top: 14px; border: 1px dashed #a9beb4; border-radius: 8px; background: #fbfdfb; cursor: pointer; text-align: center; transition: border-color .16s, background .16s; }
.file-drop:hover, .file-drop.has-file { border-color: #398675; background: #f3f9f6; }
.file-drop.is-disabled { cursor: wait; opacity: .72; }
.file-drop input { position: absolute; width: 1px; height: 1px; opacity: 0; }
.drop-icon { width: 38px; height: 38px; border-radius: 50%; font-size: 18px; }
.file-drop strong { max-width: min(100% - 24px, 560px); overflow: hidden; color: #263b34; font-size: 13px; text-overflow: ellipsis; white-space: nowrap; }
.file-drop > span:last-child { color: #73827b; font-size: 11px; }
.import-columns { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; padding: 12px 0 4px; color: #66766f; font-size: 11px; }
.import-columns > span { margin-right: 4px; }
.import-columns code { padding: 4px 6px; border: 1px solid #e2e8e4; border-radius: 4px; color: #40544c; background: #f7f9f7; font: 11px ui-monospace, SFMono-Regular, Consolas, monospace; }
.import-actions { display: flex; align-items: center; gap: 8px; margin: 12px 0; flex-wrap: wrap; }
.preview-count { margin-left: auto; color: #62736b; font-size: 12px; }
.import-error-banner { margin: 10px 0; }
.preview-table { margin-top: 10px; }
@media (max-width: 600px) { .import-guide { padding: 12px; } .preview-count { width: 100%; margin-left: 0; } }
</style>
