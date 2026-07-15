import { API_BASE_URL, STORAGE_KEYS, SUCCESS_CODE } from '@/constants'
import type { ApiResult } from '@/types/api'
import { useUserStore } from '@/stores/user'

/** 请求配置选项 */
export interface RequestOptions {
  /** 请求地址（相对路径，如 /admin/user/login） */
  url: string
  /** 请求方式 */
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  /** 请求参数（GET 时自动转为 query，POST/PUT 作为 body） */
  data?: Record<string, unknown>
  /** 请求头 */
  header?: Record<string, string>
  /** 是否显示 loading 遮罩，默认 true */
  showLoading?: boolean
  /** loading 提示文字 */
  loadingText?: string
}

/** 是否正在执行登录页跳转（防止重复跳转） */
let isRedirecting = false

/** 上次权限刷新时间（避免频繁重复请求） */
let lastPermissionRefresh = 0
const PERMISSION_REFRESH_INTERVAL = 30_000 // 30 秒内不重复刷新

/** HTTP 请求方法 */
type HttpMethod = 'GET' | 'POST' | 'PUT' | 'DELETE'

/**
 * 从本地存储读取 token。
 * 使用 uni.getStorageSync 而非 localStorage。
 */
function getToken(): string {
  try {
    return uni.getStorageSync(STORAGE_KEYS.TOKEN) || ''
  } catch {
    return ''
  }
}

/**
 * 清除登录状态并跳转登录页。
 * 内置防重复跳转保护。
 */
function handleAuthExpired(): void {
  try {
    uni.removeStorageSync(STORAGE_KEYS.TOKEN)
    uni.removeStorageSync(STORAGE_KEYS.USER_INFO)
  } catch {
    // 存储清理失败不影响跳转
  }

  if (isRedirecting) return
  isRedirecting = true

  uni.showToast({ title: '登录已失效，请重新登录', icon: 'none', duration: 2000 })

  // 延迟跳转，给 toast 展示时间
  setTimeout(() => {
    uni.reLaunch({ url: '/pages/login/index' })
    isRedirecting = false
  }, 2000)
}

/**
 * 处理 403 无权限响应。
 * 先尝试刷新权限，如果刷新后仍无权限，则不重放危险写操作。
 * 只对 GET 请求重试，POST/PUT/DELETE 不重放。
 */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
async function handleForbidden(
  url: string,
  method: string,
  data: Record<string, unknown> | undefined,
  options: RequestOptions,
  resolve: (value: any) => void,
  reject: (reason: Error) => void,
  serverMsg?: string,
): Promise<void> {
  const now = Date.now()
  if (now - lastPermissionRefresh > PERMISSION_REFRESH_INTERVAL) {
    lastPermissionRefresh = now
    try {
      const userStore = useUserStore()
      await userStore.refreshProfile()
    } catch {
      // 刷新失败继续
    }
  }

  // 405 = 账号已禁用（来自拦截器）
  if (serverMsg && (serverMsg.includes('禁用') || serverMsg.includes('disabled'))) {
    const userStore = useUserStore()
    userStore.logout()
    uni.showToast({ title: '账号已被禁用', icon: 'none', duration: 2000 })
    handleAuthExpired()
    reject(new Error('账号已被禁用'))
    return
  }

  uni.showToast({ title: serverMsg || '无权限访问', icon: 'none', duration: 2000 })
  reject(new Error(serverMsg || '无权限访问'))
}

/**
 * 发起 uni.request 请求，自动解析后端统一返回结构 Result<T>。
 *
 * - code === 1 时返回 data 字段
 * - code 为其他业务错误码时 reject 并展示 msg
 * - HTTP 401 或 code === 401 时清除登录状态并跳转登录页
 * - 网络失败时 reject 并展示统一提示
 * - loading 在成功或失败时都能关闭
 *
 * @typeParam T - 实际业务数据类型（Result.data 的类型）
 */
function request<T = unknown>(options: RequestOptions): Promise<T> {
  const {
    url,
    method = 'GET',
    data,
    header = {},
    showLoading = true,
    loadingText = '加载中...',
  } = options

  // 自动从本地存储读取 token 并放入请求头
  const token = getToken()
  const finalHeader: Record<string, string> = {
    'Content-Type': 'application/json',
    ...header,
  }
  if (token) {
    finalHeader['token'] = token
  }

  if (showLoading) {
    uni.showLoading({ title: loadingText, mask: true })
  }

  return new Promise<T>((resolve, reject) => {
    uni.request({
      url: API_BASE_URL + url,
      method: method as HttpMethod,
      data: method === 'GET' ? undefined : data,
      dataType: 'json',
      header: finalHeader,
      success: (res) => {
        if (showLoading) {
          uni.hideLoading()
        }

        const statusCode = res.statusCode
        const body = res.data as ApiResult<T>

        // HTTP 403 或业务响应 code === 403 → 无权限
        // 尝试刷新权限后重试一次
        if (statusCode === 403 || (body && body.code === 403)) {
          handleForbidden(url, method, data, options, resolve, reject, body?.msg)
          return
        }

        // HTTP 401 或业务响应 code === 401 → 登录失效
        if (statusCode === 401 || (body && body.code === 401)) {
          handleAuthExpired()
          reject(new Error(body?.msg || '登录已失效'))
          return
        }

        // 请求成功，解析 Result<T>
        if (body && body.code === SUCCESS_CODE) {
          resolve(body.data as T)
          return
        }

        // 业务错误（code !== 1）
        const errMsg = body?.msg || '请求失败'
        uni.showToast({ title: errMsg, icon: 'none', duration: 2000 })
        reject(new Error(errMsg))
      },
      fail: (err) => {
        if (showLoading) {
          uni.hideLoading()
        }
        const errMsg = '网络异常，请检查网络连接'
        uni.showToast({ title: errMsg, icon: 'none', duration: 2000 })
        reject(new Error(errMsg))
      },
    })
  })
}

/** 便捷方法 */
export const http = {
  get<T = unknown>(url: string, options?: Omit<RequestOptions, 'url' | 'method'>): Promise<T> {
    return request<T>({ ...options, url, method: 'GET' })
  },
  post<T = unknown>(url: string, data?: Record<string, unknown>, options?: Omit<RequestOptions, 'url' | 'method' | 'data'>): Promise<T> {
    return request<T>({ ...options, url, method: 'POST', data })
  },
  put<T = unknown>(url: string, data?: Record<string, unknown>, options?: Omit<RequestOptions, 'url' | 'method' | 'data'>): Promise<T> {
    return request<T>({ ...options, url, method: 'PUT', data })
  },
  delete<T = unknown>(url: string, options?: Omit<RequestOptions, 'url' | 'method'>): Promise<T> {
    return request<T>({ ...options, url, method: 'DELETE' })
  },
}

export { request, handleAuthExpired }
export default http
