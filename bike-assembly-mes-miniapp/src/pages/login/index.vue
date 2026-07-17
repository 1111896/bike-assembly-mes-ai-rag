<template>
  <view class="login-page">
    <!-- 顶部品牌区域 -->
    <view class="brand-area">
      <view class="logo-wrapper">
        <image class="logo-img" src="/static/logo.png" mode="aspectFit" />
      </view>
      <text class="app-name">自行车组装 MES</text>
      <text class="app-desc">生产执行系统 · 移动作业端</text>
    </view>

    <!-- 登录卡片 -->
    <view class="login-card">
      <!-- 账号密码登录 -->
      <view class="form-item">
        <view class="input-wrapper">
          <image class="input-icon" src="/static/icons/profile.svg" mode="aspectFit" />
          <input
            class="form-input"
            v-model="form.username"
            placeholder="请输入用户名"
            placeholder-style="color: #c9cdd4"
            :disabled="submitting"
          />
        </view>
      </view>

      <view class="form-item">
        <view class="input-wrapper">
          <image class="input-icon" src="/static/icons/lock.svg" mode="aspectFit" />
          <input
            class="form-input"
            v-model="form.password"
            :type="showPassword ? 'text' : 'password'"
            placeholder="请输入密码"
            placeholder-style="color: #c9cdd4"
            :disabled="submitting"
          />
          <view class="password-eye" @click="showPassword = !showPassword">
            <image
              v-if="showPassword"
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
        class="login-btn"
        :class="{ 'login-btn--loading': submitting }"
        :loading="submitting"
        :disabled="submitting"
        @click="handleLogin"
      >
        {{ submitting ? '登录中...' : '登 录' }}
      </button>

      <!-- 微信登录分隔线 -->
      <view class="divider">
        <view class="divider-line" />
        <text class="divider-text">其他登录方式</text>
        <view class="divider-line" />
      </view>

      <!-- 微信一键登录按钮 -->
      <button
        class="wechat-btn"
        :loading="submitting"
        :disabled="submitting"
        @click="handleWxLogin"
      >
        <image class="wechat-icon" src="/static/icons/wechat.svg" mode="aspectFit" />
        微信一键登录
      </button>
    </view>

    <!-- 底部信息 -->
    <view class="login-footer">
      <text class="footer-text">登录即表示同意</text>
      <text class="footer-link">《用户服务协议》</text>
      <text class="footer-text">和</text>
      <text class="footer-link">《隐私政策》</text>
    </view>
    <view class="version-info">
      <text class="version-text">Bike Assembly MES v1.0</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { appLoginApi, loginApi, wxLoginApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import type { LoginRequest, WxLoginResponse } from '@/types/api'

const userStore = useUserStore()
const submitting = ref(false)
const showPassword = ref(false)

const form = reactive<LoginRequest>({
  username: '',
  password: '',
})

/** 已登录用户直接跳转首页 */
onShow(() => {
  if (userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/home/index' })
  }
})

async function handleLogin(): Promise<void> {
  if (!form.username.trim()) {
    uni.showToast({ title: '请输入用户名', icon: 'none' })
    return
  }
  if (!form.password) {
    uni.showToast({ title: '请输入密码', icon: 'none' })
    return
  }

  submitting.value = true
  try {
    const data = await appLoginApi({
      username: form.username.trim(),
      password: form.password,
    })

    const userInfo = {
      id: data.id,
      username: data.username,
      nickname: data.nickname,
      roleId: data.roleId,
      token: data.accessToken || data.token,
      accessToken: data.accessToken,
      refreshToken: data.refreshToken,
      expiresIn: data.expiresIn,
      refreshExpiresIn: data.refreshExpiresIn,
      permissions: data.permissions,
      dataScope: data.dataScope,
      mustChangePassword: data.mustChangePassword,
      passwordExpired: data.passwordExpired,
    }
    userStore.login(userInfo)

    try {
      await userStore.refreshProfile(data.accessToken || data.token)
    } catch {
      // 权限刷新失败不阻塞登录
    }

    uni.showToast({ title: '登录成功', icon: 'success', duration: 1000 })
    setTimeout(() => {
      uni.reLaunch({ url: '/pages/home/index' })
    }, 1000)
  } catch {
    // 错误信息已由 request 层统一展示
  } finally {
    submitting.value = false
  }
}

/** 微信一键登录 */
async function handleWxLogin(): Promise<void> {
  submitting.value = true
  try {
    // 1. 调用微信登录获取临时 code
    console.log('[wx-login] 开始调用 uni.login...')
    let loginRes: UniApp.LoginRes
    try {
      loginRes = await uni.login({ provider: 'weixin' })
      console.log('[wx-login] uni.login 成功，code 前缀:', loginRes.code?.substring(0, 10))
    } catch (loginErr: any) {
      console.error('[wx-login] uni.login 失败:', loginErr)
      uni.showToast({ title: '微信登录初始化失败，请检查小程序 AppID 配置', icon: 'none', duration: 3000 })
      return
    }

    if (!loginRes.code) {
      console.error('[wx-login] uni.login 返回的 code 为空')
      uni.showToast({ title: '获取微信登录凭证失败，请重试', icon: 'none' })
      return
    }

    // 2. 调用后端 wx-login 接口
    console.log('[wx-login] 正在调用后端 /app/user/wx-login...')
    const res: WxLoginResponse = await wxLoginApi({ code: loginRes.code })
    console.log('[wx-login] 后端返回 status:', res.status)

    if (res.status === 1) {
      userStore.login({
        id: res.userId!,
        username: res.username!,
        nickname: res.nickname!,
        roleId: res.roleId!,
        token: res.accessToken || res.token!,
        accessToken: res.accessToken,
        refreshToken: res.refreshToken,
        expiresIn: res.expiresIn,
        refreshExpiresIn: res.refreshExpiresIn,
        permissions: res.userInfo?.permissions || res.permissions,
        dataScope: res.userInfo?.dataScope || res.dataScope,
        mustChangePassword: res.mustChangePassword,
        passwordExpired: res.passwordExpired,
      })
      try {
        await userStore.refreshProfile(res.accessToken || res.token)
      } catch {
        // 权限刷新失败不阻塞登录
      }

      // 强制改密或密码过期：跳转阻断页
      if (res.mustChangePassword === 1 || res.passwordExpired === true) {
        uni.setStorageSync('securityMustChange', res.mustChangePassword === 1)
        uni.setStorageSync('securityPwdExpired', res.passwordExpired === true)
        uni.reLaunch({ url: '/pages/security-block/index' })
        return
      }

      uni.showToast({ title: '登录成功', icon: 'success', duration: 1000 })
      setTimeout(() => {
        uni.reLaunch({ url: '/pages/home/index' })
      }, 1000)
    } else {
      console.log('[wx-login] 需要绑定账号，status:', res.status)
      uni.setStorageSync('wxTempToken', res.tempToken)
      uni.setStorageSync('wxUserId', res.userId)
      uni.setStorageSync('wxAvailableRoles', JSON.stringify(res.availableRoles || []))
      uni.navigateTo({ url: '/pages/account-bind/index' })
    }
  } catch (err: any) {
    // 这里捕获的是 wxLoginApi（HTTP 请求层）已经展示过 toast 的错误
    // 以及任何未被内层 try/catch 处理的异常
    console.error('[wx-login] 微信登录流程异常:', err?.message || err)
    // 如果 request 层没有展示 toast（例如非 HTTP 错误），这里补一个兜底提示
    if (err?.message && !err.message.includes('请求失败') && !err.message.includes('网络异常')) {
      uni.showToast({ title: err.message || '微信登录失败，请稍后重试', icon: 'none', duration: 2500 })
    }
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.login-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-height: 100vh;
  background: #f5f7fa;
  padding: 0 56rpx;
  box-sizing: border-box;
}

/* ========== 品牌区域 ========== */
.brand-area {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-top: 160rpx;
  margin-bottom: 56rpx;
}

.logo-wrapper {
  width: 120rpx;
  height: 120rpx;
  border-radius: 28rpx;
  background: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 32rpx rgba(45, 99, 255, 0.1);
  margin-bottom: 28rpx;
}

.logo-img {
  width: 72rpx;
  height: 72rpx;
}

.app-name {
  font-size: 40rpx;
  font-weight: 700;
  color: #1d2129;
  letter-spacing: 2rpx;
}

.app-desc {
  font-size: 26rpx;
  color: #86909c;
  margin-top: 12rpx;
  letter-spacing: 1rpx;
}

/* ========== 登录卡片 ========== */
.login-card {
  width: 100%;
  background: #ffffff;
  border-radius: 24rpx;
  padding: 48rpx 36rpx 40rpx;
  box-shadow: 0 4rpx 20rpx rgba(0, 0, 0, 0.04);
  box-sizing: border-box;
}

.form-item {
  margin-bottom: 24rpx;
}

.input-wrapper {
  position: relative;
  display: flex;
  align-items: center;
  background: #f7f8fa;
  border-radius: 16rpx;
  border: 2rpx solid transparent;
  transition: all 0.2s ease;
  overflow: hidden;
}

.input-wrapper:focus-within {
  border-color: #2d63ff;
  background: #ffffff;
}

.input-icon {
  width: 36rpx;
  height: 36rpx;
  margin-left: 24rpx;
  flex-shrink: 0;
  opacity: 0.4;
}

.form-input {
  flex: 1;
  height: 96rpx;
  padding: 0 20rpx;
  font-size: 30rpx;
  color: #1d2129;
  background: transparent;
}

.password-eye {
  width: 64rpx;
  height: 96rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.eye-icon {
  width: 36rpx;
  height: 36rpx;
  opacity: 0.4;
}

/* ========== 登录按钮 ========== */
.login-btn {
  width: 100%;
  height: 96rpx;
  line-height: 96rpx;
  background: #2d63ff;
  color: #ffffff;
  font-size: 32rpx;
  font-weight: 600;
  border-radius: 16rpx;
  border: none;
  margin-top: 20rpx;
  transition: all 0.2s ease;
}

.login-btn:active {
  opacity: 0.88;
  transform: scale(0.985);
}

.login-btn--loading {
  opacity: 0.72;
}

/* ========== 分隔线 ========== */
.divider {
  display: flex;
  align-items: center;
  margin: 36rpx 0 28rpx;
}

.divider-line {
  flex: 1;
  height: 1rpx;
  background: #e5e6eb;
}

.divider-text {
  padding: 0 24rpx;
  font-size: 24rpx;
  color: #c9cdd4;
}

/* ========== 微信登录按钮 ========== */
.wechat-btn {
  width: 100%;
  height: 96rpx;
  line-height: 96rpx;
  background: #f0faf4;
  color: #07c160;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 16rpx;
  border: 1rpx solid #d4f0de;
  display: flex;
  align-items: center;
  justify-content: center;
}

.wechat-btn:active {
  background: #e3f5e8;
}

.wechat-icon {
  width: 38rpx;
  height: 38rpx;
  margin-right: 12rpx;
}

/* ========== 底部 ========== */
.login-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  margin-top: 48rpx;
}

.footer-text {
  font-size: 22rpx;
  color: #c9cdd4;
}

.footer-link {
  font-size: 22rpx;
  color: #2d63ff;
}

.version-info {
  margin-top: 16rpx;
  margin-bottom: 64rpx;
}

.version-text {
  font-size: 22rpx;
  color: #c9cdd4;
}
</style>
