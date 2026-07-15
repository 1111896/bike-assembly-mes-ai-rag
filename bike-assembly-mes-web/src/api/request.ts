import axios, { type AxiosResponse, type InternalAxiosRequestConfig, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResult } from '@/types/api'

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' }
})

// ==================== Token 刷新队列 ====================

let isRefreshing = false
let pendingRequests: Array<{
  resolve: (token: string) => void
  reject: (err: any) => void
}> = []

function getAccessToken(): string | null {
  return localStorage.getItem('token')
}
function getRefreshToken(): string | null {
  return localStorage.getItem('refreshToken')
}
function saveTokens(accessToken: string, refreshToken: string) {
  localStorage.setItem('token', accessToken)
  localStorage.setItem('refreshToken', refreshToken)
}
function clearTokens() {
  localStorage.removeItem('token')
  localStorage.removeItem('refreshToken')
  localStorage.removeItem('userInfo')
}

async function doRefreshToken(): Promise<string> {
  const rt = getRefreshToken()
  if (!rt) throw new Error('No refresh token')

  const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
  const response = await axios.post(`${baseURL}/admin/user/refresh-token`, null, {
    headers: { 'token': rt, 'Content-Type': 'application/json' },
    timeout: 10000
  })

  const data = response.data
  if (data?.code === 1 && data?.data) {
    const { accessToken, refreshToken } = data.data
    saveTokens(accessToken, refreshToken)
    return accessToken
  }
  throw new Error(data?.msg || 'Refresh failed')
}

function addPendingRequest(): Promise<string> {
  return new Promise((resolve, reject) => {
    pendingRequests.push({ resolve, reject })
  })
}

function resolvePendingRequests(token: string) {
  pendingRequests.forEach(p => p.resolve(token))
  pendingRequests = []
}

function rejectPendingRequests(err: any) {
  pendingRequests.forEach(p => p.reject(err))
  pendingRequests = []
}

// ==================== 请求拦截器 ====================

service.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    // 刷新接口本身不携带旧 access token（由调用方传 refresh token）
    if (config.url?.includes('/refresh-token')) {
      return config
    }
    const token = getAccessToken()
    if (token) {
      config.headers['token'] = token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// ==================== 响应拦截器（含自动刷新） ====================

service.interceptors.response.use(
  (response: AxiosResponse<ApiResult>): any => {
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code === 1) {
      return res.data
    }
    const errMsg = res.msg || '请求失败'
    ElMessage.error(errMsg)
    return Promise.reject(new Error(errMsg))
  },
  async (error) => {
    if (!error.response) {
      ElMessage.error('网络异常，请检查连接')
      return Promise.reject(error)
    }

    const status = error.response.status
    const resData = error.response.data
    const serverMsg = resData?.message || resData?.msg || ''
    const originalRequest = error.config

    // 401 — 尝试刷新 Token
    if (status === 401 && originalRequest && !originalRequest._retry) {
      // 排除刷新接口自身，防止无限递归
      if (originalRequest.url?.includes('/refresh-token')) {
        clearTokens()
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
        return Promise.reject(error)
      }

      if (isRefreshing) {
        // 已有刷新在进行中，加入队列等待
        return addPendingRequest().then(token => {
          originalRequest.headers['token'] = token
          return service(originalRequest)
        })
      }

      originalRequest._retry = true
      isRefreshing = true

      try {
        const newToken = await doRefreshToken()
        resolvePendingRequests(newToken)
        originalRequest.headers['token'] = newToken
        return service(originalRequest)
      } catch (refreshErr) {
        rejectPendingRequests(refreshErr)
        clearTokens()
        ElMessage.error('登录已失效，请重新登录')
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
        return Promise.reject(refreshErr)
      } finally {
        isRefreshing = false
      }
    }

    // 其他状态码
    switch (status) {
      case 403:
        ElMessage.error(serverMsg || '没有权限执行此操作')
        break
      case 400:
        ElMessage.warning(serverMsg || '请求参数有误')
        break
      case 404:
        ElMessage.error(serverMsg || '请求的资源不存在')
        break
      case 500:
        ElMessage.error(serverMsg || '服务器内部错误')
        break
      default:
        ElMessage.error(serverMsg || error.message || '请求失败')
    }
    return Promise.reject(error)
  }
)

const request = {
  get<T = any>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return service.get(url, config) as Promise<T>
  },
  post<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T> {
    return service.post(url, data, config) as Promise<T>
  },
  put<T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<T> {
    return service.put(url, data, config) as Promise<T>
  },
  delete<T = any>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return service.delete(url, config) as Promise<T>
  },
  exportBlob(url: string, params?: Record<string, unknown>): Promise<AxiosResponse> {
    return service.get(url, { params, responseType: 'blob' })
  }
}

export default request
