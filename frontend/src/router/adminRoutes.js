import { STATUS } from '@/constants/status'
import { oneOf, toPageNumber } from '@/utils/query'

// 관리자 화면 경로. 화면은 src/views/admin/ 에 만들고 PlaceholderView 자리를 바꾼다.
// 목록의 조건은 주소에 둔다. 상세에 다녀오거나 새로고침해도 그대로 남는다.
const PlaceholderView = () => import('@/views/PlaceholderView.vue')

export default {
  path: '/admin',
  component: () => import('@/layouts/AdminLayout.vue'),
  meta: { role: 'ADMIN' },
  children: [
    {
      path: '',
      name: 'admin-dashboard',
      component: () => import('@/views/admin/DashboardView.vue'),
      meta: { title: 'page.adminDashboard' },
    },
    {
      path: 'items',
      name: 'admin-items',
      component: () => import('@/views/admin/ItemListView.vue'),
      props: ({ query }) => ({
        keyword: String(query.keyword ?? ''),
        status: oneOf(query.status, Object.keys(STATUS.item)),
        page: toPageNumber(query.page),
      }),
      meta: { title: 'page.adminItems' },
    },
    {
      path: 'items/new',
      name: 'admin-item-new',
      component: () => import('@/views/admin/ItemCreateView.vue'),
      meta: { title: 'page.adminItemNew' },
    },
    {
      path: 'items/:id(\\d+)',
      name: 'admin-item-detail',
      component: () => import('@/views/admin/ItemDetailView.vue'),
      props: ({ params, query }) => ({ id: params.id, created: String(query.created ?? '') }),
      meta: { title: 'page.adminItemDetail' },
    },
    {
      path: 'rentals',
      name: 'admin-rentals',
      component: () => import('@/views/admin/RentalListView.vue'),
      props: ({ query }) => ({
        keyword: String(query.keyword ?? ''),
        progress: oneOf(query.progress, ['UNRETURNED', 'RETURNED']),
        page: toPageNumber(query.page),
      }),
      meta: { title: 'page.adminRentals' },
    },
    {
      path: 'rentals/:id(\\d+)',
      name: 'admin-rental-detail',
      component: () => import('@/views/admin/RentalDetailView.vue'),
      props: true,
      meta: { title: 'page.rentalDetail' },
    },
    {
      path: 'returns',
      name: 'admin-returns',
      component: () => import('@/views/admin/ReturnRequestListView.vue'),
      props: ({ query }) => ({
        status: oneOf(query.status, ['PENDING', 'COMPLETED'], 'PENDING'),
        page: toPageNumber(query.page),
      }),
      meta: { title: 'page.adminReturns' },
    },
    {
      path: 'overdue',
      name: 'admin-overdue',
      component: () => import('@/views/admin/OverdueView.vue'),
      props: ({ query }) => ({
        tab: oneOf(query.tab, ['rentals', 'members', 'attention'], 'rentals'),
        type: oneOf(query.type, ['OVERDUE', 'DUE_SOON']),
        page: toPageNumber(query.page),
      }),
      meta: { title: 'page.adminOverdue' },
    },
    {
      path: 'members',
      name: 'admin-members',
      component: () => import('@/views/admin/MemberListView.vue'),
      props: ({ query }) => ({
        keyword: String(query.keyword ?? ''),
        status: oneOf(query.status, Object.keys(STATUS.member)),
        page: toPageNumber(query.page),
      }),
      meta: { title: 'page.adminMembers' },
    },
    {
      path: 'members/:id(\\d+)',
      name: 'admin-member-detail',
      component: () => import('@/views/admin/MemberDetailView.vue'),
      props: ({ params, query }) => ({
        id: params.id,
        tab: oneOf(query.tab, ['current', 'all'], 'current'),
        page: toPageNumber(query.page),
      }),
      meta: { title: 'page.adminMemberDetail' },
    },
  ],
}
