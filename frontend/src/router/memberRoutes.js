// 회원 화면 경로. 화면을 만들면 PlaceholderView 자리를 실제 화면으로 바꾼다.
const PlaceholderView = () => import('@/views/PlaceholderView.vue')

export default {
  path: '/',
  component: () => import('@/layouts/MemberLayout.vue'),
  meta: { role: 'MEMBER' },
  children: [
    { path: '', name: 'home', redirect: { name: 'items' } },
    { path: 'items', name: 'items', component: PlaceholderView, meta: { title: '물품 목록' } },
    {
      path: 'items/:id(\\d+)',
      name: 'item-detail',
      component: PlaceholderView,
      meta: { title: '물품 상세' },
    },
    { path: 'rentals', name: 'rentals', component: PlaceholderView, meta: { title: '내 대여' } },
    {
      path: 'rentals/:id(\\d+)',
      name: 'rental-detail',
      component: PlaceholderView,
      meta: { title: '대여 상세' },
    },
    {
      path: 'me',
      name: 'me',
      component: () => import('@/views/member/MyInfoView.vue'),
      meta: { title: '내 정보' },
    },
  ],
}
