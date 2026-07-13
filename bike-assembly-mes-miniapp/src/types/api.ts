/**
 * 后端统一返回结构 Result<T>
 *
 * code:
 *   1  - 成功
 *   0  - 业务错误
 *   400 - 参数校验错误
 *   401 - 未登录/登录失效
 *   403 - 无权限
 *   500 - 服务器未知异常
 */
export interface ApiResult<T = unknown> {
  code: number
  msg: string
  data: T
  path?: string
  timestamp?: string
  requestId?: string
}

// ==================== 登录 ====================

/** 登录请求 - 对应后端 UserLoginDTO */
export interface LoginRequest {
  username: string
  password: string
}

/** 登录响应 - 对应后端 UserLoginVO */
export interface LoginResponse {
  id: number
  username: string
  nickname: string
  roleId: number
  token: string
}

/** 当前用户信息（存储用） */
export interface UserInfo {
  id: number
  username: string
  nickname: string
  roleId: number
  token: string
}

// ==================== 分页 ====================

/** 分页查询参数 */
export interface PageQuery {
  page?: number
  size?: number
}

/** 分页结果 - 对应后端 PageResult<T> */
export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
  pages: number
}
