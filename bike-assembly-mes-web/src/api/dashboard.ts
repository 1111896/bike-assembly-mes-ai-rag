import request from './request'

/** 生产运营看板聚合数据 */
export function getDashboardOverview() {
  return request.get('/admin/dashboard/overview')
}
