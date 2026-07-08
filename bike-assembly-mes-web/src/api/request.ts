import axios, { type AxiosResponse, type InternalAxiosRequestConfig, type AxiosRequestConfig } from 'axios'
import { ElMessage, ElNotification } from 'element-plus'
import type { ApiResult } from '@/types/api'

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' }
})

// 请求拦截器：自动携带 token
service.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers['token'] = token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器
service.interceptors.response.use(
  (response: AxiosResponse<ApiResult>): any => {
    // blob 类型（导出文件）直接返回 response
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    // code === 1 表示成功
    if (res.code === 1) {
      return res.data
    }
    // 业务错误：展示后端返回的具体原因
    const errMsg = res.msg || '请求失败'
    ElMessage.error(errMsg)
    return Promise.reject(new Error(errMsg))
  },
  (error) => {
    // 无响应体 → 网络错误
    if (!error.response) {
      ElMessage.error('网络异常，请检查连接')
      return Promise.reject(error)
    }

    const status = error.response.status
    const resData = error.response.data
    // 优先取后端返回的 message，其次取 msg
    const serverMsg = resData?.message || resData?.msg || ''

    switch (status) {
      case 401:
        // 登录失效：清除 token 并跳转登录页
        localStorage.removeItem('token')
        localStorage.removeItem('userInfo')
        ElMessage.error(serverMsg || '登录已失效，请重新登录')
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
        break
      case 403:
        // 无权限
        ElMessage.error(serverMsg || '没有权限执行此操作')
        break
      case 400:
        // 参数校验错误
        ElMessage.warning(serverMsg || '请求参数有误')
        break
      case 404:
        ElMessage.error(serverMsg || '请求的资源不存在')
        break
      case 500:
        // 服务器内部错误
        ElMessage.error(serverMsg || '服务器内部错误')
        break
      default:
        // 其他 HTTP 错误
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
  /** 导出 blob 专用：返回完整响应 */
  exportBlob(url: string, params?: Record<string, unknown>): Promise<AxiosResponse> {
    return service.get(url, { params, responseType: 'blob' })
  }
}

export default request
