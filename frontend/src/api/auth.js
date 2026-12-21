import { http, publicHttp } from './http'

export async function login({ email, password }) {
  const { data } = await publicHttp.post('/auth/login', { email, password })
  return data // { accessToken, refreshToken }
}

// 구글 버튼에 쓰는 앱 ID. 서버에 설정하지 않았으면 null
export async function fetchGoogleClientId() {
  const { data } = await publicHttp.get('/auth/google')
  return data.clientId
}

// credential은 구글 버튼이 준 ID 토큰이다. 처음이면 서버가 회원을 만든다.
export async function loginWithGoogle(credential) {
  const { data } = await publicHttp.post('/auth/google', { credential })
  return data // login과 같다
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
