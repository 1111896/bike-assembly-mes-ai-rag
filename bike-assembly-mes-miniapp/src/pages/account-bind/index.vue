<template>
  <view class="bind-page">
    <view class="bind-header">
      <view class="bind-icon-wrap">
        <image class="bind-icon-img" src="/static/icons/wechat.svg" mode="aspectFit" />
      </view>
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
          placeholder-style="color: #a7b1c2"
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
            placeholder-style="color: #a7b1c2"
          />
          <view class="password-toggle" @click="showExistingPwd = !showExistingPwd">
            <image
              v-if="showExistingPwd"
              class="eye-icon"
              src="/static/icons/eye-open.svg"
              mode="aspectFit"
            />
            <image
              v-else
              class="eye-icon"
              src="/static/icons/eye-closed.svg"
              mode="aspectFit"
            />
          </view>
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
          placeholder-style="color: #a7b1c2"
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
  const rolesJson = uni.getStorageSync('wxAvailableRoles') || '[]'
  try {
    availableRoles.value = JSON.parse(rolesJson)
  } catch {
    availableRoles.value = []
  }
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
    const tempToken = uni.getStorageSync('wxTempToken')
    uni.setStorageSync('token', tempToken)

    const res: WxBindResponse = await wxBindApi({
      bindType: 'existing',
      username: existingForm.username.trim(),
      password: existingForm.password,
    })

    await onBindSuccess(res)
  } catch {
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
    const tempToken = uni.getStorageSync('wxTempToken')
    uni.setStorageSync('token', tempToken)

    const res: WxBindResponse = await wxBindApi({
      bindType: 'new',
      nickname: newForm.nickname.trim(),
      roleId: newForm.roleId,
    })

    await onBindSuccess(res)
  } catch {
    uni.removeStorageSync('token')
  } finally {
    submitting.value = false
  }
}

/** 绑定/注册成功后的统一处理 */
async function onBindSuccess(res: WxBindResponse): Promise<void> {
  userStore.login({
    id: res.userId,
    username: res.username,
    nickname: res.nickname,
    roleId: res.roleId,
    token: res.accessToken || res.token,
    accessToken: res.accessToken,
    refreshToken: res.refreshToken,
    expiresIn: res.expiresIn,
    refreshExpiresIn: res.refreshExpiresIn,
    permissions: res.permissions,
    dataScope: res.dataScope,
    mustChangePassword: res.mustChangePassword,
    passwordExpired: res.passwordExpired,
  })

  await userStore.refreshProfile(res.accessToken || res.token)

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
  background: #f3f6fb;
  padding: 60rpx 40rpx 0;
}

/* ========== 头部 ========== */
.bind-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 40rpx;
}

.bind-icon-wrap {
  width: 100rpx;
  height: 100rpx;
  border-radius: 24rpx;
  background: #f0faf4;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 24rpx;
}

.bind-icon-img {
  width: 56rpx;
  height: 56rpx;
}

.bind-title {
  font-size: 36rpx;
  font-weight: 700;
  color: #172033;
}

.bind-subtitle {
  font-size: 26rpx;
  color: #7b8aa0;
  margin-top: 12rpx;
  text-align: center;
  line-height: 1.5;
}

/* ========== Tab 切换 ========== */
.bind-tabs {
  width: 100%;
  display: flex;
  background: #dfe6ef;
  border-radius: 12rpx;
  padding: 6rpx;
  margin-bottom: 32rpx;
}

.tab-item {
  flex: 1;
  text-align: center;
  padding: 18rpx 0;
  font-size: 28rpx;
  font-weight: 500;
  color: #475569;
  border-radius: 10rpx;
  transition: all 0.2s ease;
}

.tab-item--active {
  background: #ffffff;
  color: #2563eb;
  font-weight: 600;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.06);
}

/* ========== 表单卡片 ========== */
.bind-form {
  width: 100%;
  background: #ffffff;
  border-radius: 24rpx;
  padding: 40rpx 36rpx;
  box-shadow: 0 4rpx 20rpx rgba(0, 0, 0, 0.04);
}

.form-item {
  margin-bottom: 28rpx;
}

.form-label {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #172033;
  margin-bottom: 14rpx;
}

.form-input {
  width: 100%;
  height: 88rpx;
  background: #f7f9fc;
  border-radius: 18rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #172033;
  box-sizing: border-box;
  border: 2rpx solid transparent;
  transition: all 0.2s ease;
}

.form-input:focus {
  border-color: #2563eb;
  background: #ffffff;
}

.password-wrapper {
  position: relative;
  width: 100%;
}

.password-wrapper .form-input {
  padding-right: 80rpx;
}

.password-toggle {
  position: absolute;
  right: 8rpx;
  top: 50%;
  transform: translateY(-50%);
  width: 56rpx;
  height: 56rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2;
}

.eye-icon {
  width: 36rpx;
  height: 36rpx;
  opacity: 0.4;
}

.form-picker {
  width: 100%;
  height: 88rpx;
  background: #f7f9fc;
  border-radius: 18rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #172033;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-sizing: border-box;
}

.picker-placeholder {
  color: #a7b1c2;
}

.picker-arrow {
  font-size: 40rpx;
  color: #a7b1c2;
  font-weight: 300;
  transform: rotate(90deg);
}

/* ========== 按钮 ========== */
.bind-btn {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
  background: #2563eb;
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 18rpx;
  border: none;
  margin-top: 16rpx;
}

.bind-btn:active {
  opacity: 0.85;
}

.form-hint {
  display: block;
  font-size: 24rpx;
  color: #a7b1c2;
  text-align: center;
  margin-top: 24rpx;
  line-height: 1.6;
}

/* ========== 底部 ========== */
.bind-footer {
  margin-top: 48rpx;
  padding-bottom: 60rpx;
}

.footer-text {
  font-size: 28rpx;
  color: #2563eb;
}
</style>
