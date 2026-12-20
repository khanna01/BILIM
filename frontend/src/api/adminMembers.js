import { http } from './http'
import { toPage } from './page'

// 회원 목록. 관리자 계정과 탈퇴 회원도 함께 온다.
export async function fetchAdminMembers({ keyword, status, page = 1, size = 20 }) {
  const { data } = await http.get('/admin/members', {
    params: { keyword: keyword || undefined, status: status || undefined, page, size },
  })
  return toPage(data)
}

export async function fetchAdminMember(id) {
  const { data } = await http.get(`/admin/members/${id}`)
  return data
}

// 이용 정지(SUSPENDED)와 해제(ACTIVE). 바뀐 회원 상세를 돌려준다.
export async function changeMemberStatus(id, { status, reason }) {
  const { data } = await http.patch(`/admin/members/${id}/status`, { status, reason })
  return data
}
