import { onSessionExpired } from '@/api/http'
import { loadTokens, TOKEN_KEY } from '@/api/tokenStorage'
import { useAuthStore } from '@/stores/auth'

// 화면 이동이 아닌 곳에서 로그인이 풀렸을 때 로그인 화면으로 보낸다.
export function connectSessionEvents(router) {
  function goToLogin() {
    const auth = useAuthStore()
    auth.clear()
    const current = router.currentRoute.value
    if (current.meta.role) {
      router.push({ name: 'login', query: { redirect: current.fullPath, expired: '1' } })
    }
  }

  // 토큰을 더 쓸 수 없다고 서버가 답했을 때
  onSessionExpired(goToLogin)

  // 다른 탭에서 로그아웃하거나 다른 계정으로 로그인했을 때
  window.addEventListener('storage', (event) => {
    if (event.key !== TOKEN_KEY && event.key !== null) return
    const auth = useAuthStore()
    const tokens = loadTokens()
    if (!tokens && auth.isLoggedIn) {
      goToLogin()
    } else if (tokens?.email && auth.isLoggedIn && tokens.email !== auth.user.email) {
      // 구글 로그인은 내 정보를 받은 뒤 이메일을 채우므로 그 전에는 비어 있다.
      window.location.reload()
    }
  })
}
