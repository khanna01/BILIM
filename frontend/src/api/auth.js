import { http, publicHttp } from './http'

export async function login({ email, password }) {
  const { data } = await publicHttp.post('/auth/login', { email, password })
  return data // { accessToken, refreshToken }
}

export async function logout() {
  await http.post('/auth/logout')
}
