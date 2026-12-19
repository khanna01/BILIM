import { watch } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { loadTokens } from '@/api/tokenStorage'
import { locale, t } from '@/i18n'
import { useAuthStore } from '@/stores/auth'
import adminRoutes from './adminRoutes'
import memberRoutes from './memberRoutes'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  scrollBehavior: (to, from, savedPosition) => savedPosition ?? { top: 0 },
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/auth/LoginView.vue'),
      meta: { title: 'page.login', guestOnly: true },
    },
    {
      path: '/signup',
      name: 'signup',
      component: () => import('@/views/auth/SignupView.vue'),
      meta: { title: 'page.signup', guestOnly: true },
    },
    memberRoutes,
    adminRoutes,
    {
      path: '/server-error',
      name: 'server-error',
      component: () => import('@/views/ServerErrorView.vue'),
      meta: { title: 'page.serverError' },
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: 'page.notFound' },
    },
  ],
})

// 화면 접근 규칙. 실제 권한 검사는 서버가 하고, 여기서는 맞는 화면으로 안내만 한다.
router.beforeEach(async (to) => {
  const needsCheck = to.meta.role || to.meta.guestOnly
  if (!needsCheck) return

  const auth = useAuthStore()
  try {
    await auth.restore()
  } catch {
    // 토큰이 남아 있으면 로그인이 풀린 것이 아니라 내 정보를 받지 못한 것이다.
    if (loadTokens()) {
      return { name: 'server-error', query: { redirect: to.fullPath } }
    }
  }

  if (to.meta.role && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  const isWrongRole = to.meta.role && to.meta.role !== auth.user?.role
  if (isWrongRole || (to.meta.guestOnly && auth.isLoggedIn)) {
    return homeOf(auth)
  }
})

// 탭 제목. meta.title에는 문구의 key를 적는다. 화면을 옮기거나 언어를 바꾸면 새로 쓴다.
function updateTitle() {
  const { title } = router.currentRoute.value.meta
  document.title = title ? `${t(title)} · ${t('app.name')}` : t('app.name')
}
router.afterEach(updateTitle)
watch(locale, updateTitle)

export function homeOf(auth) {
  return { name: auth.isAdmin ? 'admin-dashboard' : 'items' }
}

export default router
