import http from '@/utils/request'
import { API_BASE_URL, STORAGE_KEYS } from '@/constants'
import type { LoginRequest, LoginResponse, WxLoginRequest, WxLoginResponse, WxBindRequest, WxBindResponse, UserProfileVO } from '@/types/api'

/**
 * 用户认证 API。
 *
 * 微信小程序登录：POST /app/user/wx-login
 * 用户名密码登录：POST /admin/user/login
 * 账号绑定：      POST /app/user/wx-bind
 * 获取用户信息：  GET  /app/user/me
 */

/**
 * 微信小程序登录。
 * POST /app/user/wx-login
 */
export function wxLoginApi(data: WxLoginRequest): Promise<WxLoginResponse> {
  return http.post<WxLoginResponse>('/app/user/wx-login', data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '微信登录中...',
  })
}

/**
 * 验证并绑定已有系统账号；使用独立的临时凭据。
 * POST /app/user/wx-bind
 */
export function wxBindApi(data: WxBindRequest, tempToken: string): Promise<WxBindResponse> {
  return http.post<WxBindResponse>('/app/user/wx-bind', data as unknown as Record<string, unknown>, {
    header: { token: tempToken },
    showLoading: true,
    loadingText: '绑定中...',
  })
}

/**
 * 用户名密码登录（Web 管理端）。
 * POST /admin/user/login
 */
export function loginApi(data: LoginRequest): Promise<LoginResponse> {
  return http.post<LoginResponse>('/admin/user/login', data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '登录中...',
  })
}

/**
 * App 端（小程序）用户名密码登录。
 * POST /app/user/login — 签发 App 端 Token，与 admin 端使用不同签名密钥。
 */
export function appLoginApi(data: LoginRequest): Promise<LoginResponse> {
  return http.post<LoginResponse>('/app/user/login', data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '登录中...',
  })
}

export function faceChallengeApi(): Promise<{ challengeId: string; expiresIn: string }> {
  return http.post('/app/user/face-challenge', {}, { showLoading: false })
}

export function faceDetectionApi(imageBase64: string): Promise<{ faceCount: number; boxes: Array<{ x: number; y: number; width: number; height: number }>; quality: boolean; code: string; message: string }> {
  // Public preview requests deliberately avoid token refresh, loading overlays and toast spam.
  return new Promise((resolve, reject) => uni.request({
    url: API_BASE_URL + '/app/user/face-detection', method: 'POST',
    header: { 'Content-Type': 'application/json' }, data: { imageBase64 }, timeout: 8000,
    success: response => {
      const body = response.data as any
      if (response.statusCode === 200 && body?.code === 1) resolve(body.data)
      else {
        const message = body?.msg || '实时检测暂不可用'
        const code = body?.code
        const status = response.statusCode
        reject(new Error(code === undefined ? `${message}（HTTP ${status}）` : `${message}（接口码 ${code}，HTTP ${status}）`))
      }
    },
    fail: (error: any) => {
      const detail = error?.errMsg || '网络请求失败'
      const code = error?.errCode ?? error?.errno ?? error?.code
      reject(new Error(code === undefined || String(detail).includes(String(code))
        ? `实时检测请求失败：${detail}`
        : `实时检测请求失败：${detail}（${code}）`))
    },
  }))
}

export interface FaceTemplateDetail {
  registered: boolean; usable: boolean; indexStatus: string
  cleanupStatus?: 'NOT_REQUIRED' | 'PENDING' | 'ERROR' | 'COMPLETED'
  enrollmentSource?: string; updatedAt?: string; consentedAt?: string
}

export type ShortcutKey = 'workOrder' | 'workProcess' | 'inspection' | 'andon' | 'repair' | 'inventory' | 'aiAssistant'
export interface HomePreference { shortcutKeys: ShortcutKey[] }
export function getHomePreferenceApi(): Promise<HomePreference> {
  return http.get('/app/user/home-preference', { showLoading: false })
}
export function saveHomePreferenceApi(shortcutKeys: ShortcutKey[]): Promise<HomePreference> {
  return http.put('/app/user/home-preference', { shortcutKeys }, { showLoading: true, loadingText: '保存工作台设置...' })
}

export function getFaceTemplateDetailApi(): Promise<FaceTemplateDetail> {
  return http.get('/app/user/face-template/detail', { showLoading: false })
}
export function getFaceReadinessDetailApi(): Promise<{ ready: boolean; enrollmentReady: boolean; demoMode: boolean; reason: string }> {
  return http.get('/app/user/face-readiness/detail', { showLoading: false })
}

export function faceLoginApi(data: { username?: string; challengeId: string; frames: [string, string, string] }): Promise<LoginResponse> {
  return http.post<LoginResponse>('/app/user/face-login', data, {
    showLoading: true,
    loadingText: '人脸识别中...',
  })
}

export function registerFaceTemplateApi(data: { imageBase64?: string; images?: string[]; frames?: string[]; consent: boolean }): Promise<void> {
  return http.post<void>('/app/user/face-template', data, {
    showLoading: true,
    loadingText: '注册人脸模板...',
  })
}

export function revokeFaceTemplateApi(): Promise<void> {
  return http.delete<void>('/app/user/face-template', { showLoading: true, loadingText: '撤销人脸模板...' })
}

export function getFaceTemplateStatusApi(): Promise<boolean> {
  return http.get<boolean>('/app/user/face-template', { showLoading: false })
}

export function getFaceReadinessApi(): Promise<boolean> {
  return http.get<boolean>('/app/user/face-readiness', { showLoading: false })
}

/**
 * 获取当前登录用户档案信息（权限、角色等）。
 * GET /app/user/me
 * @param tokenOverride 可选，直接传入 token 绕过 storage 读取（用于登录后立即刷新权限的场景）
 */
export function getUserProfile(tokenOverride?: string): Promise<UserProfileVO> {
  const options = tokenOverride ? { header: { 'token': tokenOverride } } : {}
  return http.get<UserProfileVO>('/app/user/me', options)
}

/**
 * App 安全退出（撤销服务端 Refresh Token 会话）。
 * POST /app/user/logout
 */
export function appLogoutApi(): Promise<void> {
  return http.post<void>('/app/user/logout', undefined, { showLoading: false, header: { token: uni.getStorageSync(STORAGE_KEYS.REFRESH_TOKEN) || '' } })
}
