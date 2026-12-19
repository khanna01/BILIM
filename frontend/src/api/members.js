import { http, publicHttp } from './http'
import { loadTokens } from './tokenStorage'

export async function signup({ name, email, password }) {
  const { data } = await publicHttp.post('/members', { name, email, password })
  return data // { id, name, email }
}

// 로그인한 사람의 정보 { name, email, role, ... }
export async function fetchMe() {
  try {
    const { data } = await http.get('/members/me')
    return data
  } catch (error) {
    if (error.response?.data?.code === 'NOT_FOUND') {
      return guessMe()
    }
    throw error
  }
}

// TODO(#23): 내 정보 API가 main에 들어오면 이 함수를 지운다.
// 그전까지는 역할을 알려 주는 API가 없어, 관리자 전용 경로의 응답으로 구분한다.
// 없는 대여 번호 0을 조회하면 회원은 FORBIDDEN, 관리자는 RENTAL_NOT_FOUND를 받는다.
// 프록시 오류 같은 다른 403·404와 섞이지 않게 상태 번호가 아니라 code로 본다.
async function guessMe() {
  const email = loadTokens()?.email ?? ''
  const role = await http.get('/admin/rentals/0').then(
    () => 'ADMIN',
    (error) => {
      const code = error.response?.data?.code
      if (code === 'RENTAL_NOT_FOUND') return 'ADMIN'
      if (code === 'FORBIDDEN') return 'MEMBER'
      throw error
    },
  )
  return { name: email.split('@')[0], email, role }
}
