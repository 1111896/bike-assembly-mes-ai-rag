<template>
  <PageContainer title="用户管理">
    <template #header>
      <el-button type="primary" @click="handleAdd" v-permission="'admin:user:manage'">
        <el-icon><Plus /></el-icon> 新增用户
      </el-button>
    </template>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-input v-model="searchForm.username" placeholder="用户名" clearable />
      <el-input v-model="searchForm.nickname" placeholder="昵称" clearable />
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="resetSearch">重置</el-button>
    </div>

    <!-- 表格 -->
    <el-table :data="tableData" border stripe v-loading="loading" style="width: 100%">
      <el-table-column prop="userId" label="ID" width="80" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column prop="nickname" label="昵称" width="120" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column label="角色" width="120">
        <template #default="{ row }">
          {{ getRoleName(row.roleId) }}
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
      <el-table-column label="操作" min-width="310" fixed="right">
        <template #default="{ row }">
          <el-button type="primary" link size="small" @click="handleEdit(row)" v-permission="'admin:user:manage'">编辑</el-button>
          <el-button type="primary" link size="small" @click="openFaceDialog(row)" v-permission="'admin:user:manage'">人脸模板</el-button>
          <el-button
            v-if="row.loginFailCount >= 5"
            type="warning" link size="small"
            @click="handleUnlock(row)"
            v-permission="'admin:user:unlock'"
          >
            解锁
          </el-button>
          <el-button type="warning" link size="small" @click="showResetPwdDialog(row)" v-permission="'admin:user:manage'">重置密码</el-button>
          <el-popconfirm title="确定删除该用户吗？" @confirm="handleDelete(row.userId)">
            <template #reference>
              <el-button type="danger" link size="small" v-permission="'admin:user:manage'">删除</el-button>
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
    <!-- 重置密码对话框 -->
    <el-dialog
      v-model="resetPwdVisible"
      title="重置密码"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 16px">
        <template #title>
          确认重置用户 <strong>{{ resetTargetUser?.username }}</strong> 的密码？
        </template>
        <ul style="margin: 8px 0 0 16px; padding: 0">
          <li>重置后用户下次登录必须修改密码</li>
          <li>该用户当前所有登录会话将失效</li>
        </ul>
      </el-alert>
      <el-form :model="resetPwdForm" label-width="80px">
        <el-form-item label="新密码">
          <el-input v-model="resetPwdForm.newPassword" type="password" show-password placeholder="请输入新密码（至少8位）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetPwdVisible = false">取消</el-button>
        <el-button type="primary" @click="handleResetPassword" :loading="resettingPwd">确认重置</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="faceDialogVisible" title="录入人脸模板" width="520px" :close-on-click-modal="false" :close-on-press-escape="!faceSubmitting" :show-close="!faceSubmitting">
      <el-alert type="info" :closable="false" show-icon>
        {{ faceTarget?.username }}：选择 1～3 张清晰的本人照片。只保存加密特征和可检索向量，不保存原图。
      </el-alert>
      <el-alert v-if="faceDetail" :type="faceStatus.type" :closable="false" show-icon>
        {{ faceStatus.label }} · {{ faceStatus.description }}
        <span> · 来源：{{ faceDetail.enrollmentSource === 'ADMIN_UPLOAD' ? '管理员代录入' : faceDetail.enrollmentSource === 'SELF_CAMERA' ? '本人摄像头' : '本人上传' }}</span>
        <span v-if="faceDetail.updatedAt"> · 更新时间：{{ faceDetail.updatedAt }}</span>
      </el-alert>
      <FaceEventTimeline :events="faceEvents" :error="faceEventsError" />
      <details v-if="faceReadiness" class="face-diagnostics"><summary>管理员诊断</summary>
        <p>{{ faceReadiness.reason }}</p>
        <p>模型：{{ faceReadiness.weightsLoaded ? '就绪' : '未就绪' }} · 向量库：{{ faceReadiness.vectorStoreReady ? '就绪' : '未就绪' }} · 密钥：{{ faceReadiness.encryptionKeyConfigured ? '已配置' : '未配置' }} · 阈值：{{ faceReadiness.effectiveThreshold }}（{{ faceReadiness.thresholdCalibrated ? '已标定' : faceReadiness.demoMode ? '演示模式，未标定' : '待标定' }}）</p>
      </details>
      <input ref="faceFileInput" type="file" accept="image/jpeg,image/png,image/webp" multiple hidden @change="handleFaceFiles" />
      <div class="face-upload-row">
        <el-button @click="faceFileInput?.click()" :disabled="faceSubmitting || faceImages.length >= 3">选择图片</el-button>
        <span>{{ faceImages.length }} / 3</span>
      </div>
      <ul class="face-file-list">
        <li v-for="(file, index) in faceImages" :key="index">
          <img :src="file.preview" :alt="file.name" class="face-thumbnail" /><span>{{ file.name }}</span>
          <el-button text type="danger" :disabled="faceSubmitting" @click="faceImages.splice(index, 1)">移除</el-button>
        </li>
      </ul>
      <el-checkbox v-model="faceConsent" :disabled="faceSubmitting">我已确认获得该用户本人授权，并已告知人脸模板用途。</el-checkbox>
      <template #footer>
        <el-button :disabled="faceSubmitting" @click="faceDialogVisible = false">关闭</el-button>
        <el-button type="primary" :loading="faceSubmitting" :disabled="!faceConsent || !faceImages.length" @click="submitFaceTemplate">保存模板</el-button>
        <el-button v-if="faceHasTemplate" type="danger" plain :loading="faceSubmitting" @click="removeFaceTemplate">撤销模板</el-button>
      </template>
    </el-dialog>

    <!-- 新增/编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑用户' : '新增用户'"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" :placeholder="isEdit ? '留空则不修改密码' : '请输入密码'" show-password />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="请输入昵称" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="角色" prop="roleId">
          <el-select v-model="form.roleId" placeholder="请选择角色" style="width:100%">
            <el-option
              v-for="r in roleOptions"
              :key="r.roleId"
              :label="r.roleName"
              :value="r.roleId"
            />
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
import { reactive, ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import PageContainer from '@/components/PageContainer.vue'
import { getSysUserList, createSysUser, updateSysUser, deleteSysUser } from '@/api/sysUser'
import { getSysRoleList } from '@/api/sysRole'
import request from '@/api/request'
import { getFaceTemplateDetail, getFaceDiagnostics, getFaceEvents, registerUserFaceTemplate, revokeUserFaceTemplate, type FaceEvent } from '@/api/face'
import { facePresentation } from '@/utils/facePresentation'
import FaceEventTimeline from '@/components/FaceEventTimeline.vue'
import type { SysUser, SysRole } from '@/types/api'

const tableData = ref<SysUser[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editId = ref<number>()

const roleOptions = ref<SysRole[]>([])

const searchForm = reactive({
  username: '',
  nickname: ''
})
const query = reactive({ page: 1, size: 15 })
const total = ref(0)
const faceDialogVisible = ref(false)
const faceSubmitting = ref(false)
const faceConsent = ref(false)
const faceHasTemplate = ref(false)
const faceTarget = ref<SysUser | null>(null)
const faceFileInput = ref<HTMLInputElement>()
const faceImages = ref<{ name: string; imageBase64: string; preview: string }[]>([])
const faceDetail = ref<Awaited<ReturnType<typeof getFaceTemplateDetail>> | null>(null)
const faceReadiness = ref<Awaited<ReturnType<typeof getFaceDiagnostics>> | null>(null)
const faceStatus = computed(() => facePresentation(faceDetail.value, faceReadiness.value))
const faceEvents = ref<FaceEvent[]>([])
const faceEventsError = ref('')
let faceGeneration = 0
let facePoll = 0
watch(faceDialogVisible, visible => {
  if (!visible) { faceGeneration += 1; faceSubmitting.value = false; faceImages.value = []; faceConsent.value = false; window.clearInterval(facePoll) }
})
onBeforeUnmount(() => { faceGeneration += 1; faceImages.value = []; window.clearInterval(facePoll) })
async function refreshFaceDetail(id: number, generation: number) {
  try {
    const detail = await getFaceTemplateDetail(id)
    if (generation === faceGeneration && faceDialogVisible.value) { faceDetail.value = detail; faceHasTemplate.value = detail.registered }
  } catch { /* Request layer reports errors. */ }
}

async function refreshFaceEvents(id: number, generation: number) {
  try {
    const result = await getFaceEvents(id)
    if (generation === faceGeneration && faceDialogVisible.value) { faceEvents.value = result; faceEventsError.value = '' }
  } catch { if (generation === faceGeneration && faceDialogVisible.value) faceEventsError.value = '记录暂时无法读取，请稍后刷新。' }
}


const form = reactive<SysUser>({
  username: '',
  password: '',
  nickname: '',
  phone: '',
  roleId: 1,
  status: '0'
})

const rules = computed<FormRules>(() => ({
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: isEdit.value
    ? []
    : [{ required: true, message: '请输入密码', trigger: 'blur' }],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入手机号', trigger: 'blur' }],
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}))

onMounted(() => {
  fetchList()
  fetchRoleOptions()
})

async function fetchRoleOptions() {
  try {
    const res = await getSysRoleList({ page: 1, size: 999 })
    roleOptions.value = Array.isArray(res?.records) ? res.records : (Array.isArray(res) ? res : [])
  } catch {
    roleOptions.value = []
  }
}

function getRoleName(roleId: number | undefined): string {
  if (roleId == null) return '-'
  const role = roleOptions.value.find(r => r.roleId === roleId)
  return role?.roleName || String(roleId)
}

async function fetchList() {
  loading.value = true
  try {
    const res = await getSysUserList({ page: query.page, size: query.size, ...searchForm })
    tableData.value = Array.isArray(res?.records) ? res.records : []
    total.value = res?.total ?? 0
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { loading.value = false }
}

async function openFaceDialog(row: SysUser) {
  if (faceSubmitting.value || !row.userId) return
  const generation = ++faceGeneration
  faceTarget.value = row; faceImages.value = []; faceConsent.value = false
  faceHasTemplate.value = false; faceDetail.value = null; faceReadiness.value = null; faceEvents.value = []; faceEventsError.value = ''
  faceDialogVisible.value = true
  window.clearInterval(facePoll)
  await refreshFaceDetail(row.userId, generation)
  const readiness = await getFaceDiagnostics().catch(() => null)
  if (generation !== faceGeneration) return
  faceReadiness.value = readiness
  await refreshFaceEvents(row.userId, generation)
  if (generation !== faceGeneration || !faceDialogVisible.value) return
  facePoll = window.setInterval(() => {
    if (!document.hidden) {
      void getFaceDiagnostics().then(value => { if (generation === faceGeneration) faceReadiness.value = value }).catch(() => { if (generation === faceGeneration) faceReadiness.value = null })
      if (['PENDING', 'ERROR'].includes(faceDetail.value?.indexStatus || '') || ['PENDING', 'ERROR'].includes(faceDetail.value?.cleanupStatus || '')) {
        void refreshFaceDetail(row.userId!, generation)
        void refreshFaceEvents(row.userId!, generation)
      }
    }
  }, 5000)
}

async function handleFaceFiles(event: Event) {
  if (faceSubmitting.value) return
  const generation = faceGeneration
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files || [])
  input.value = ''
  if (files.length + faceImages.value.length > 3) {
    ElMessage.warning('最多选择 3 张图片')
    return
  }
  for (const file of files) {
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 4 * 1024 * 1024) {
      ElMessage.warning(`${file.name} 格式不支持或超过 4 MB`)
      return
    }
  }
  const loaded = await Promise.all(files.map(file => new Promise<{ name: string; imageBase64: string; preview: string }>((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve({ name: file.name, imageBase64: String(reader.result).split(',')[1], preview: String(reader.result) })
    reader.onerror = reject
    reader.readAsDataURL(file)
  })))
  if (generation === faceGeneration && faceDialogVisible.value) faceImages.value.push(...loaded)
}

async function submitFaceTemplate() {
  if (faceSubmitting.value || !faceTarget.value?.userId || !faceConsent.value || !faceImages.value.length) return
  const target = faceTarget.value.userId
  const generation = faceGeneration
  faceSubmitting.value = true
  try {
    if (faceHasTemplate.value) {
      await ElMessageBox.confirm('该账号已有模板，继续将永久替换原模板。', '确认替换', { type: 'warning' })
    }
    if (generation !== faceGeneration || !faceDialogVisible.value || !faceConsent.value) return
    await registerUserFaceTemplate(target, {
      images: faceImages.value.map(item => item.imageBase64),
      consent: true
    })
    if (generation !== faceGeneration || !faceDialogVisible.value) return
    faceImages.value = []; faceConsent.value = false
    await Promise.all([refreshFaceDetail(target, generation), refreshFaceEvents(target, generation)])
    if (generation === faceGeneration && faceDialogVisible.value) ElMessage.success('人脸特征已保存，正在同步向量库')
  } catch { if (generation === faceGeneration && faceDialogVisible.value) void refreshFaceEvents(target, generation) }
  finally { if (generation === faceGeneration) faceSubmitting.value = false }
}

async function removeFaceTemplate() {
  if (faceSubmitting.value || !faceTarget.value?.userId) return
  const target = faceTarget.value.userId
  const generation = faceGeneration
  faceSubmitting.value = true
  try {
    await ElMessageBox.confirm('撤销后该用户将无法使用人脸登录。', '撤销人脸模板', { type: 'warning' })
    if (generation !== faceGeneration || !faceDialogVisible.value) return
    await revokeUserFaceTemplate(target)
    await Promise.all([refreshFaceDetail(target, generation), refreshFaceEvents(target, generation)])
    if (generation === faceGeneration && faceDialogVisible.value) ElMessage.success('人脸模板已撤销，特征正在清理')
  } catch { if (generation === faceGeneration && faceDialogVisible.value) void refreshFaceEvents(target, generation) }
  finally { if (generation === faceGeneration) faceSubmitting.value = false }
}


function handleSearch() {
  query.page = 1
  fetchList()
}

function resetSearch() {
  query.page = 1
  searchForm.username = ''
  searchForm.nickname = ''
  fetchList()
}

function resetForm() {
  form.username = ''
  form.password = ''
  form.nickname = ''
  form.phone = ''
  form.roleId = roleOptions.value.length > 0 ? (roleOptions.value[0].roleId ?? 1) : 1
  form.status = '0'
}

function handleAdd() {
  isEdit.value = false
  editId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: SysUser) {
  isEdit.value = true
  editId.value = row.userId
  form.username = row.username
  form.password = ''
  form.nickname = row.nickname
  form.phone = row.phone
  form.roleId = row.roleId
  form.status = row.status
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      const submitData = { ...form }
      if (!submitData.password) delete submitData.password
      await updateSysUser(editId.value, submitData)
      ElMessage.success('编辑成功')
    } else {
      await createSysUser({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { submitting.value = false }
}

async function handleDelete(id: number) {
  try {
    await deleteSysUser(id)
    ElMessage.success('删除成功')
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
}

// ==================== 重置密码 ====================

const resetPwdVisible = ref(false)
const resettingPwd = ref(false)
const resetTargetUser = ref<SysUser | null>(null)
const resetPwdForm = reactive({ newPassword: '' })

function showResetPwdDialog(row: SysUser) {
  resetTargetUser.value = row
  resetPwdForm.newPassword = ''
  resetPwdVisible.value = true
}

async function handleResetPassword() {
  if (!resetPwdForm.newPassword || resetPwdForm.newPassword.length < 8) {
    ElMessage.warning('请输入至少8位的新密码')
    return
  }
  if (!resetTargetUser.value?.userId) return

  resettingPwd.value = true
  try {
    await request.put(`/admin/sys-user/${resetTargetUser.value.userId}/reset-password`, {
      newPassword: resetPwdForm.newPassword,
    })
    ElMessage.success('密码已重置，用户下次登录需修改密码')
    resetPwdVisible.value = false
    fetchList()
  } catch { /* 已在 request 拦截器中处理 */ }
  finally { resettingPwd.value = false }
}

// ==================== 解锁账号 ====================

async function handleUnlock(row: SysUser) {
  if (!row.userId) return
  try {
    await ElMessageBox.confirm(
      `确认解锁用户 "${row.username}" 的账号吗？解锁后该用户可以重新登录。`,
      '解锁账号',
      { type: 'warning' }
    )
    await request.put(`/admin/sys-user/${row.userId}/unlock`)
    ElMessage.success('账号已解锁')
    fetchList()
  } catch (e: any) {
    if (e !== 'cancel') { /* 已在 request 拦截器中处理 */ }
  }
}
</script>

<style scoped>
.face-thumbnail { width: 72px; height: 72px; object-fit: cover; border-radius: 6px; margin: 6px 12px 6px 0; }
.face-diagnostics { margin-top: 12px; font-size: 12px; color: var(--el-text-color-secondary); }
.face-upload-row { display: flex; align-items: center; gap: 12px; margin: 18px 0 8px; color: var(--el-text-color-secondary); font-size: 13px; }
.face-file-list { margin: 0 0 14px; padding: 0; list-style: none; }
.face-file-list li { display: flex; align-items: center; justify-content: space-between; min-height: 34px; border-bottom: 1px solid var(--el-border-color-lighter); }
</style>
