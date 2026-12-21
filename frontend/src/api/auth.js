import { http, publicHttp } from './http'

export async function login({ email, password }) {
  const { data } = await publicHttp.post('/auth/login', { email, password })
  return data // { accessToken, refreshToken }
}

export async function logout() {
  await http.post('/auth/logout')
}

// 가입된 이메일이면 재설정 링크를 메일로 보낸다. 가입 여부와 관계없이 응답은 같다.
export async function requestPasswordReset(email) {
  await publicHttp.post('/auth/password-reset/request', { email })
}

export async function resetPassword({ token, newPassword }) {
  await publicHttp.post('/auth/password-reset/confirm', { token, newPassword })
}
