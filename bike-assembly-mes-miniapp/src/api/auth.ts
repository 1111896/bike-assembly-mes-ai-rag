import http from '@/utils/request'
import type { LoginRequest, LoginResponse } from '@/types/api'

/**
 * 用户认证 API - 复用后端现有 /admin/user/login 接口
 *
 * 第一阶段直接复用管理端登录接口，
 * 后续如创建 /app/** 专用接口再切换。
 */

/**
 * 用户登录。
 * POST /admin/user/login
 */
export function loginApi(data: LoginRequest): Promise<LoginResponse> {
  return http.post<LoginResponse>('/admin/user/login', data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '登录中...',
  })
}
