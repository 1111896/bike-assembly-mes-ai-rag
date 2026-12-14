import axios from 'axios'

/** Capture the refresh credential before local state is cleared. Never use the access token. */
export function revokeWebSession(refreshToken: string | null): Promise<unknown> {
  if (!refreshToken) return Promise.resolve()
  const url = new URL(import.meta.env.VITE_API_BASE_URL || '/', window.location.origin + '/')
  url.pathname = url.pathname.replace(/\/+$/, '') + '/admin/user/logout'
  url.search = ''
  url.hash = ''
  return axios.post(url.toString(), null, {
    headers: { 'X-Refresh-Token': refreshToken },
    timeout: 10000,
  })
}
