/** Authentication credentials are scoped to the current browser tab. */
export const authStorage = sessionStorage

export function clearAuthStorage(): void {
  authStorage.removeItem('token')
  authStorage.removeItem('refreshToken')
  authStorage.removeItem('userInfo')
}
