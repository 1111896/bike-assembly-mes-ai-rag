<template>
  <view class="login-page">
    <view class="login-header">
      <text class="login-icon">🚲</text>
      <text class="login-title">自行车组装 MES</text>
      <text class="login-subtitle">生产执行系统 · 移动作业端</text>
    </view>

    <view class="login-form">
      <view class="form-item">
        <text class="form-label">用户名</text>
        <input
          class="form-input"
          v-model="form.username"
          placeholder="请输入用户名"
          placeholder-style="color: #b0b8c1"
          :disabled="submitting"
        />
      </view>

      <view class="form-item">
        <text class="form-label">密码</text>
        <view class="password-wrapper">
          <input
            class="form-input"
            v-model="form.password"
            :type="showPassword ? 'text' : 'password'"
            placeholder="请输入密码"
            placeholder-style="color: #b0b8c1"
            :disabled="submitting"
          />
          <text class="password-toggle" @click="showPassword = !showPassword">
            {{ showPassword ? '🙈' : '👁' }}
          </text>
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
      <view class="login-divider">
        <text class="divider-text">或</text>
      </view>

      <!-- 微信一键登录按钮 -->
      <button
        class="wechat-btn"
        :loading="submitting"
        :disabled="submitting"
        @click="handleWxLogin"
      >
        <text class="wechat-btn-icon">💬</text>
        微信一键登录
      </button>
    </view>

    <view class="login-footer">
      <text class="footer-text">Bike Assembly MES v1.0</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { loginApi, wxLoginApi } from '@/api/auth'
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
  // 表单空校验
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
    const data = await loginApi({
      username: form.username.trim(),
      password: form.password,
    })

    // 登录成功：保存状态
    const userInfo = {
      id: data.id,
      username: data.username,
      nickname: data.nickname,
      roleId: data.roleId,
      token: data.token,
    }
    userStore.login(userInfo)

    // 获取用户权限信息
    try {
      await userStore.refreshProfile()
    } catch {
      // 权限刷新失败不阻塞登录，首页会再次尝试
    }

    uni.showToast({ title: '登录成功', icon: 'success', duration: 1000 })
    setTimeout(() => {
      uni.reLaunch({ url: '/pages/home/index' })
    }, 1000)
  } catch {
    // 错误信息已由 request 层统一展示，此处仅确保状态恢复
  } finally {
    submitting.value = false
  }
}

/** 微信一键登录 */
async function handleWxLogin(): Promise<void> {
  submitting.value = true
  try {
    // 1. 调用微信登录获取临时 code
    const loginRes = await uni.login({ provider: 'weixin' })

    // 2. 调用后端微信登录接口
    const res: WxLoginResponse = await wxLoginApi({ code: loginRes.code })

    if (res.status === 1) {
      // 完整登录成功
      userStore.login({
        id: res.userId!,
        username: res.username!,
        nickname: res.nickname!,
        roleId: res.roleId!,
        token: res.token!,
      })
      // 获取用户权限信息
      try {
        await userStore.refreshProfile()
      } catch {
        // 权限刷新失败不阻塞登录，首页会再次尝试
      }
      uni.showToast({ title: '登录成功', icon: 'success', duration: 1000 })
      setTimeout(() => {
        uni.reLaunch({ url: '/pages/home/index' })
      }, 1000)
    } else {
      // 需要绑定或选择角色，跳转到绑定页
      uni.setStorageSync('wxTempToken', res.tempToken)
      uni.setStorageSync('wxUserId', res.userId)
      uni.setStorageSync('wxAvailableRoles', JSON.stringify(res.availableRoles || []))
      uni.navigateTo({ url: '/pages/account-bind/index' })
    }
  } catch {
    // 错误信息已由 request 层统一展示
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
  justify-content: center;
  min-height: 100vh;
  background: #f0f2f5;
  padding: 0 60rpx;
}

.login-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 80rpx;
}

.login-icon {
  font-size: 96rpx;
  margin-bottom: 24rpx;
}

.login-title {
  font-size: 44rpx;
  font-weight: 700;
  color: #1a2332;
  letter-spacing: 4rpx;
}

.login-subtitle {
  font-size: 26rpx;
  color: #8492a6;
  margin-top: 16rpx;
}

.login-form {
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

.login-btn {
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

.login-btn::after {
  border: none;
}

.login-btn:active {
  opacity: 0.85;
}

.login-btn--loading {
  opacity: 0.7;
}

.login-divider {
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 36rpx 0;
}

.login-divider::before,
.login-divider::after {
  content: '';
  flex: 1;
  height: 1rpx;
  background: #e5e9ef;
}

.divider-text {
  padding: 0 24rpx;
  font-size: 26rpx;
  color: #8492a6;
}

.wechat-btn {
  width: 100%;
  height: 92rpx;
  line-height: 92rpx;
  background: #07C160;
  color: #ffffff;
  font-size: 32rpx;
  font-weight: 600;
  border-radius: 12rpx;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
}

.wechat-btn::after {
  border: none;
}

.wechat-btn:active {
  opacity: 0.85;
}

.wechat-btn-icon {
  font-size: 36rpx;
  margin-right: 12rpx;
}

.login-footer {
  margin-top: 64rpx;
}

.footer-text {
  font-size: 24rpx;
  color: #b0b8c1;
}
</style>
