<template>
  <view class="bind-page">
    <view class="bind-header">
      <text class="bind-icon">🔗</text>
      <text class="bind-title">微信账号绑定</text>
      <text class="bind-subtitle">首次登录需要绑定已有账号或注册新账号</text>
    </view>

    <!-- 绑定模式切换 -->
    <view class="bind-tabs">
      <view
        class="tab-item"
        :class="{ 'tab-item--active': bindMode === 'existing' }"
        @click="bindMode = 'existing'"
      >
        绑定已有账号
      </view>
      <view
        class="tab-item"
        :class="{ 'tab-item--active': bindMode === 'new' }"
        @click="bindMode = 'new'"
      >
        注册新账号
      </view>
    </view>

    <!-- 模式 1：绑定已有账号 -->
    <view class="bind-form" v-if="bindMode === 'existing'">
      <view class="form-item">
        <text class="form-label">用户名</text>
        <input
          class="form-input"
          v-model="existingForm.username"
          placeholder="请输入已有账号用户名"
          placeholder-style="color: #b0b8c1"
        />
      </view>

      <view class="form-item">
        <text class="form-label">密码</text>
        <view class="password-wrapper">
          <input
            class="form-input"
            v-model="existingForm.password"
            :type="showExistingPwd ? 'text' : 'password'"
            placeholder="请输入密码"
            placeholder-style="color: #b0b8c1"
          />
          <text class="password-toggle" @click="showExistingPwd = !showExistingPwd">
            {{ showExistingPwd ? '🙈' : '👁' }}
          </text>
        </view>
      </view>

      <button
        class="bind-btn"
        :loading="submitting"
        :disabled="submitting"
        @click="handleBindExisting"
      >
        绑定并登录
      </button>

      <text class="form-hint">验证通过后，该账号将与您的微信号关联，后续可直接微信一键登录</text>
    </view>

    <!-- 模式 2：注册新账号 -->
    <view class="bind-form" v-else>
      <view class="form-item">
        <text class="form-label">昵称</text>
        <input
          class="form-input"
          v-model="newForm.nickname"
          placeholder="请输入您的姓名或昵称"
          placeholder-style="color: #b0b8c1"
        />
      </view>

      <view class="form-item">
        <text class="form-label">选择身份</text>
        <picker
          :range="roleNames"
          :value="roleIndex"
          @change="onRoleChange"
        >
          <view class="form-picker" :class="{ 'picker-placeholder': newForm.roleId === null }">
            {{ newForm.roleId !== null ? roleNames[roleIndex] : '请选择您的身份 / 角色' }}
            <text class="picker-arrow">›</text>
          </view>
        </picker>
      </view>

      <button
        class="bind-btn"
        :loading="submitting"
        :disabled="submitting"
        @click="handleBindNew"
      >
        注册并登录
      </button>

      <text class="form-hint">注册后您将以此身份使用系统，后续可直接微信一键登录</text>
    </view>

    <view class="bind-footer">
      <text class="footer-text" @click="handleBackToLogin">返回登录页</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref, computed } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { wxBindApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import type { RoleOption, WxBindResponse } from '@/types/api'

const userStore = useUserStore()
const submitting = ref(false)
const bindMode = ref<'existing' | 'new'>('existing')
const showExistingPwd = ref(false)

// 角色数据
const availableRoles = ref<RoleOption[]>([])
const roleNames = computed(() => availableRoles.value.map(r => r.roleName))
const roleIndex = ref(0)

// 绑定已有账号表单
const existingForm = reactive({
  username: '',
  password: '',
})

// 注册新账号表单
const newForm = reactive({
  nickname: '',
  roleId: null as number | null,
})

/** 页面入口守卫 + 加载角色数据 */
onLoad(() => {
  // 从 storage 加载微信登录时返回的角色列表
  const rolesJson = uni.getStorageSync('wxAvailableRoles') || '[]'
  try {
    availableRoles.value = JSON.parse(rolesJson)
  } catch {
    availableRoles.value = []
  }
  // 设置默认角色
  if (availableRoles.value.length > 0) {
    newForm.roleId = availableRoles.value[0].roleId
  }
})

/** 页面显示时检查 tempToken */
onShow(() => {
  const tempToken = uni.getStorageSync('wxTempToken')
  if (!tempToken) {
    uni.showToast({ title: '请先登录', icon: 'none' })
    setTimeout(() => uni.reLaunch({ url: '/pages/login/index' }), 800)
  }
})

function onRoleChange(e: { detail: { value: number } }) {
  roleIndex.value = e.detail.value
  newForm.roleId = availableRoles.value[e.detail.value]?.roleId ?? null
}

/** 绑定已有账号 */
async function handleBindExisting(): Promise<void> {
  if (!existingForm.username.trim()) {
    uni.showToast({ title: '请输入用户名', icon: 'none' })
    return
  }
  if (!existingForm.password) {
    uni.showToast({ title: '请输入密码', icon: 'none' })
    return
  }

  submitting.value = true
  try {
    // 使用 temp token 鉴权
    const tempToken = uni.getStorageSync('wxTempToken')
    uni.setStorageSync('token', tempToken) // request 层会读取此 key 作为请求头

    const res: WxBindResponse = await wxBindApi({
      bindType: 'existing',
      username: existingForm.username.trim(),
      password: existingForm.password,
    })

    // 绑定成功
    await onBindSuccess(res)
  } catch {
    // request 层已展示错误
    uni.removeStorageSync('token')
  } finally {
    submitting.value = false
  }
}

/** 注册新账号 */
async function handleBindNew(): Promise<void> {
  if (!newForm.nickname.trim()) {
    uni.showToast({ title: '请输入昵称', icon: 'none' })
    return
  }
  if (newForm.roleId === null) {
    uni.showToast({ title: '请选择身份', icon: 'none' })
    return
  }

  submitting.value = true
  try {
    // 使用 temp token 鉴权
    const tempToken = uni.getStorageSync('wxTempToken')
    uni.setStorageSync('token', tempToken)

    const res: WxBindResponse = await wxBindApi({
      bindType: 'new',
      nickname: newForm.nickname.trim(),
      roleId: newForm.roleId,
    })

    // 注册成功
    await onBindSuccess(res)
  } catch {
    uni.removeStorageSync('token')
  } finally {
    submitting.value = false
  }
}

/** 绑定/注册成功后的统一处理 */
async function onBindSuccess(res: WxBindResponse): Promise<void> {
  // 保存用户信息和正式 token
  userStore.login({
    id: res.userId,
    username: res.username,
    nickname: res.nickname,
    roleId: res.roleId,
    token: res.token,
    permissions: res.permissions,
    dataScope: res.dataScope,
  })

  // 获取用户权限信息
  await userStore.refreshProfile()

  // 清理临时数据
  uni.removeStorageSync('wxTempToken')
  uni.removeStorageSync('wxUserId')
  uni.removeStorageSync('wxAvailableRoles')

  uni.showToast({ title: '绑定成功', icon: 'success', duration: 1000 })
  setTimeout(() => {
    uni.reLaunch({ url: '/pages/home/index' })
  }, 1000)
}

/** 返回登录页 */
function handleBackToLogin(): void {
  uni.removeStorageSync('wxTempToken')
  uni.removeStorageSync('wxUserId')
  uni.removeStorageSync('wxAvailableRoles')
  uni.reLaunch({ url: '/pages/login/index' })
}
</script>

<style scoped>
.bind-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-height: 100vh;
  background: #f0f2f5;
  padding: 60rpx 60rpx 0;
}

.bind-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 48rpx;
}

.bind-icon {
  font-size: 80rpx;
  margin-bottom: 20rpx;
}

.bind-title {
  font-size: 40rpx;
  font-weight: 700;
  color: #1a2332;
}

.bind-subtitle {
  font-size: 26rpx;
  color: #8492a6;
  margin-top: 12rpx;
  text-align: center;
}

.bind-tabs {
  width: 100%;
  display: flex;
  background: #e8ecf1;
  border-radius: 12rpx;
  padding: 6rpx;
  margin-bottom: 40rpx;
}

.tab-item {
  flex: 1;
  text-align: center;
  padding: 18rpx 0;
  font-size: 28rpx;
  font-weight: 500;
  color: #606a78;
  border-radius: 10rpx;
  transition: background 0.2s;
}

.tab-item--active {
  background: #ffffff;
  color: #2d63ff;
  font-weight: 600;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.06);
}

.bind-form {
  width: 100%;
  background: #ffffff;
  border-radius: 16rpx;
  padding: 48rpx 40rpx;
  box-shadow: 0 4rpx 24rpx rgba(0, 0, 0, 0.06);
}

.form-item {
  margin-bottom: 36rpx;
}

.form-label {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #3c4a5c;
  margin-bottom: 16rpx;
}

.form-input {
  width: 100%;
  height: 88rpx;
  background: #f7f8fa;
  border-radius: 12rpx;
  padding: 0 28rpx;
  font-size: 30rpx;
  color: #1a2332;
  box-sizing: border-box;
  border: 2rpx solid transparent;
  transition: border-color 0.2s;
}

.form-input:focus {
  border-color: #2d63ff;
  background: #ffffff;
}

.password-wrapper {
  position: relative;
  width: 100%;
}

.password-wrapper .form-input {
  padding-right: 88rpx;
}

.password-toggle {
  position: absolute;
  right: 20rpx;
  top: 50%;
  transform: translateY(-50%);
  font-size: 40rpx;
  line-height: 1;
  z-index: 2;
}

.form-picker {
  width: 100%;
  height: 88rpx;
  background: #f7f8fa;
  border-radius: 12rpx;
  padding: 0 28rpx;
  font-size: 30rpx;
  color: #1a2332;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-sizing: border-box;
}

.picker-placeholder {
  color: #b0b8c1;
}

.picker-arrow {
  font-size: 44rpx;
  color: #b0b8c1;
  font-weight: 300;
  transform: rotate(90deg);
}

.bind-btn {
  width: 100%;
  height: 92rpx;
  line-height: 92rpx;
  background: #2d63ff;
  color: #ffffff;
  font-size: 32rpx;
  font-weight: 600;
  border-radius: 12rpx;
  border: none;
  margin-top: 20rpx;
}

.bind-btn::after {
  border: none;
}

.bind-btn:active {
  opacity: 0.85;
}

.form-hint {
  display: block;
  font-size: 24rpx;
  color: #b0b8c1;
  text-align: center;
  margin-top: 24rpx;
  line-height: 1.6;
}

.bind-footer {
  margin-top: 48rpx;
  padding-bottom: 60rpx;
}

.footer-text {
  font-size: 28rpx;
  color: #2d63ff;
}
</style>
