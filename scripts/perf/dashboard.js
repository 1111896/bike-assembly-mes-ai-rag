import http from 'k6/http'
import { check, sleep } from 'k6'
import { Rate } from 'k6/metrics'

const dashboardSuccess = new Rate('dashboard_success')

export const options = {
  vus: 50,
  duration: '5m',
  thresholds: {
    dashboard_success: ['rate>=0.99'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
}

const baseUrl = __ENV.BASE_URL || 'http://localhost:18081'
const token = __ENV.TOKEN

export default function () {
  const days = [7, 14, 30][__VU % 3]
  const response = http.get(`${baseUrl}/admin/dashboard/screen?days=${days}`, {
    headers: { token: token || '', 'X-Request-Id': `k6-${__VU}-${__ITER}` },
    tags: { endpoint: 'dashboard-screen' },
  })
  const validResponse = check(response, {
    'dashboard status is 200': value => value.status === 200,
    'dashboard returns JSON': value => (value.headers['Content-Type'] || '').includes('application/json'),
  })
  dashboardSuccess.add(validResponse)
  sleep(1)
}
