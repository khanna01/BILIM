// 관리자 화면 경로. 화면은 src/views/admin/ 에 만들고 PlaceholderView 자리를 바꾼다.
const PlaceholderView = () => import('@/views/PlaceholderView.vue')

export default {
  path: '/admin',
  component: () => import('@/layouts/AdminLayout.vue'),
  meta: { role: 'ADMIN' },
  children: [
    { path: '', name: 'admin-dashboard', component: PlaceholderView, meta: { title: '관리 현황' } },
    { path: 'items', name: 'admin-items', component: PlaceholderView, meta: { title: '물품 관리' } },
    {
      path: 'items/new',
      name: 'admin-item-new',
      component: PlaceholderView,
      meta: { title: '물품 등록' },
    },
    {
      path: 'items/:id(\\d+)',
      name: 'admin-item-detail',
      component: PlaceholderView,
      meta: { title: '물품 상세·수정' },
    },
    {
      path: 'rentals',
      name: 'admin-rentals',
      component: PlaceholderView,
      meta: { title: '대여 관리' },
    },
    {
      path: 'rentals/:id(\\d+)',
      name: 'admin-rental-detail',
      component: PlaceholderView,
      meta: { title: '대여 상세' },
    },
    {
      path: 'returns',
      name: 'admin-returns',
      component: PlaceholderView,
      meta: { title: '반납 신청 관리' },
    },
    {
      path: 'overdue',
      name: 'admin-overdue',
      component: PlaceholderView,
      meta: { title: '연체 관리' },
    },
    {
      path: 'members',
      name: 'admin-members',
      component: PlaceholderView,
      meta: { title: '회원 관리' },
    },
    {
      path: 'members/:id(\\d+)',
      name: 'admin-member-detail',
      component: PlaceholderView,
      meta: { title: '회원 상세' },
    },
  ],
}
