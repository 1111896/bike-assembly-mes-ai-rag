import { beforeEach, describe, expect, it, vi } from 'vitest'
import axios from 'axios'
import { revokeWebSession } from '../logoutSession'

vi.mock('axios', () => ({ default: { post: vi.fn().mockResolvedValue({ data: { code: 1 } }) } }))

describe('web session revocation', () => {
  beforeEach(() => { vi.clearAllMocks(); sessionStorage.clear() })
  it('uses the captured refresh token after local authentication has been cleared', async () => {
    sessionStorage.setItem('refreshToken', 'refresh-credential')
    sessionStorage.setItem('token', 'access-credential')
    const captured = sessionStorage.getItem('refreshToken')
    sessionStorage.clear()
    await revokeWebSession(captured)
    expect(axios.post).toHaveBeenCalledWith(expect.stringContaining('/admin/user/logout'), null, {
      headers: { 'X-Refresh-Token': 'refresh-credential' }, timeout: 10000,
    })
  })
  it('does not substitute an access token when no refresh credential exists', async () => {
    sessionStorage.setItem('token', 'access-only')
    await revokeWebSession(null)
    expect(axios.post).not.toHaveBeenCalled()
  })
})
