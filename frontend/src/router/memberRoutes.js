import { MEMBER_ITEM_STATUSES } from '@/constants/status'

// 회원 화면 경로
export default {
  path: '/',
  component: () => import('@/layouts/MemberLayout.vue'),
  meta: { role: 'MEMBER' },
  children: [
    { path: '', name: 'home', redirect: { name: 'items' } },
    {
      path: 'items',
      name: 'items',
      component: () => import('@/views/member/ItemListView.vue'),
      // 검색 조건을 주소에 두면 상세에 다녀오거나 새로고침해도 그대로 남는다.
      // 주소는 누구나 고칠 수 있으므로 쓸 수 없는 값은 기본값으로 바꾼다.
      props: ({ query }) => ({
        keyword: String(query.keyword ?? ''),
        status: MEMBER_ITEM_STATUSES.includes(query.status) ? query.status : '',
        sort: query.sort === 'name' ? 'name' : '',
        size: ['24', '48'].includes(query.size) ? Number(query.size) : 12,
        category: String(query.category ?? ''),
        page: Math.max(1, Number.parseInt(query.page) || 1),
      }),
      meta: { title: 'page.items' },
    },
    {
      path: 'items/:id(\\d+)',
      name: 'item-detail',
      component: () => import('@/views/member/ItemDetailView.vue'),
      props: true,
      meta: { title: 'page.itemDetail' },
    },
    {
      path: 'rentals',
      name: 'rentals',
      component: () => import('@/views/member/RentalListView.vue'),
      props: ({ query }) => ({
        progress: query.progress === 'RETURNED' ? 'RETURNED' : 'UNRETURNED',
        page: Math.max(1, Number.parseInt(query.page) || 1),
      }),
      meta: { title: 'page.rentals' },
    },
    {
      path: 'rentals/:id(\\d+)',
      name: 'rental-detail',
      component: () => import('@/views/member/RentalDetailView.vue'),
      props: true,
      meta: { title: 'page.rentalDetail' },
    },
    {
      path: 'me',
      name: 'me',
      component: () => import('@/views/member/MyInfoView.vue'),
      meta: { title: 'page.myInfo' },
    },
  ],
}
