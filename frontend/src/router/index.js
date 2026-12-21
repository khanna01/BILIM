import { watch } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { loadTokens } from '@/api/tokenStorage'
import { locale, t } from '@/i18n'
import { useAuthStore } from '@/stores/auth'
import ServerErrorView from '@/views/ServerErrorView.vue'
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
      path: '/login/google', // 구글 콘솔에 등록한 주소라 바꾸면 콘솔도 함께 고쳐야 한다
      name: 'google-login',
      component: () => import('@/views/auth/GoogleLoginView.vue'),
      meta: { title: 'page.googleLogin' },
    },
    {
      path: '/signup',
      name: 'signup',
      component: () => import('@/views/auth/SignupView.vue'),
      meta: { title: 'page.signup', guestOnly: true },
    },
    {
      path: '/forgot-password',
      name: 'forgot-password',
      component: () => import('@/views/auth/ForgotPasswordView.vue'),
      meta: { title: 'page.forgotPassword' }, // 로그인한 브라우저에서 만료된 링크를 연 사람도 다시 요청할 수 있다
    },
    {
      path: '/reset-password',
      name: 'reset-password',
      component: () => import('@/views/auth/ResetPasswordView.vue'),
      meta: { title: 'page.resetPassword' },
    },
    memberRoutes,
    adminRoutes,
    {
      path: '/server-error',
      name: 'server-error',
      component: ServerErrorView, // 연결이 끊긴 때 쓰는 화면이라 나중에 내려받지 않는다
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

// 화면 파일은 처음 열 때 내려받는다. 연결이 끊겼거나, 새로 배포돼 옛 파일이 없어졌으면 이동이 실패한다.
// 그대로 두면 메뉴를 눌러도 아무 일이 없으므로 안내 화면으로 보내고, 서버에 닿으면 새 파일을 받게 페이지를 다시 연다.
router.onError(async (error, to, from) => {
  await router.replace({ name: 'server-error', query: { redirect: to.fullPath } })

  if (from.matched.length === 0) return // 페이지를 열자마자 실패했으면 다시 열어도 같으므로 되풀이하지 않는다
  const { href } = router.resolve(to.fullPath)
  const reachable = await fetch(href, { cache: 'no-store' }).then(({ ok }) => ok, () => false)
  // 확인하는 사이 「다시 시도」 등으로 다른 화면에 갔으면 그대로 둔다.
  if (reachable && router.currentRoute.value.name === 'server-error') window.location.assign(href)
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
