import { http, publicHttp } from './http'

// 사진을 올리는 데 시간이 걸릴 수 있어 기본 제한(10초)보다 길게 둔다.
const FILE_TIMEOUT = 60000

export async function signup({ name, email, password }) {
  const { data } = await publicHttp.post('/members', { name, email, password })
  return data // { id, name, email }
}

// 로그인한 사람의 정보 { id, email, name, role, status, overdue, hasPassword, profileImageUrl, createdAt }
export async function fetchMe() {
  const { data } = await http.get('/members/me')
  return data
}

// 방금 받아 아직 저장하지 않은 토큰의 회원 이메일
export async function fetchEmail(accessToken) {
  const headers = { Authorization: `Bearer ${accessToken}` }
  const { data } = await publicHttp.get('/members/me', { headers })
  return data.email
}

// 이름을 바꾼다. 응답은 fetchMe와 같다.
export async function updateMyName(name) {
  const { data } = await http.patch('/members/me', { name })
  return data
}

// 프로필 사진을 올리거나 바꾼다. 응답은 fetchMe와 같다.
export async function saveMyPhoto(file) {
  const form = new FormData()
  form.append('file', file)
  const { data } = await http.put('/members/me/profile-image', form, { timeout: FILE_TIMEOUT })
  return data
}

export async function deleteMyPhoto() {
  const { data } = await http.delete('/members/me/profile-image')
  return data
}

// 성공하면 서버가 지금 쓰는 기기까지 모든 로그인을 끊는다.
export async function changePassword({ currentPassword, newPassword }) {
  await http.put('/members/me/password', { currentPassword, newPassword })
}

export async function withdraw(password) {
  await http.post('/members/me/withdrawal', { password })
}

// 비밀번호가 없는 회원은 가입할 때 쓴 구글 계정으로 다시 확인한다.
export async function withdrawWithGoogle(credential) {
  await http.post('/members/me/withdrawal/google', { credential })
}
