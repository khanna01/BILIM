import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import { fetchMe } from '@/api/members'
import { clearTokens, loadTokens, saveTokens } from '@/api/tokenStorage'

// 로그인한 사람이 누구인지 보관한다. 토큰 자체는 api 폴더가 다룬다.
export const useAuthStore = defineStore('auth', () => {
  const user = ref(null)
  const isLoggedIn = computed(() => user.value !== null)
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  async function login({ email, password }) {
    await signIn(await authApi.login({ email, password }), email)
  }

  async function loginWithGoogle(credential) {
    // 가입한 이메일은 내 정보를 받아야 알 수 있어 그 뒤에 채운다.
    await signIn(await authApi.loginWithGoogle(credential), '')
    const tokens = loadTokens()
    if (tokens && user.value) {
      saveTokens({ ...tokens, email: user.value.email })
    }
  }

  // 받은 토큰을 저장하고 내 정보를 조회한다. 조회하지 못하면 로그인하지 않은 것으로 되돌린다.
  async function signIn(tokens, email) {
    saveTokens({ ...tokens, email })
    try {
      await loadUser()
    } catch (error) {
      clearTokens()
      throw error
    }
  }

  // 새로고침하면 메모리의 user가 비므로, 토큰이 남아 있으면 다시 조회한다.
  async function restore() {
    if (!user.value && loadTokens()) {
      await loadUser()
    }
  }

  // 내 정보를 새로 받아 user를 바꾼다.
  // 역할을 모르면 보낼 화면을 정할 수 없어 화면 이동이 끝없이 반복되므로 오류로 처리한다.
  async function loadUser() {
    const email = loadTokens()?.email
    const me = await fetchMe()
    if (me.role !== 'MEMBER' && me.role !== 'ADMIN') {
      throw new Error(`알 수 없는 역할: ${me.role}`)
    }
    // 응답을 기다리는 사이 로그아웃했거나 다른 계정으로 로그인했다면 옛 정보를 넣지 않는다.
    if (loadTokens()?.email === email) {
      user.value = me
    }
  }

  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // 서버에 닿지 못해도 이 브라우저에서는 로그아웃한다.
    }
    clear()
  }

  function clear() {
    clearTokens()
    user.value = null
  }

  return { user, isLoggedIn, isAdmin, login, loginWithGoogle, restore, loadUser, logout, clear }
})
