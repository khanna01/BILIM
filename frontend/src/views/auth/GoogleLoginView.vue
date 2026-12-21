<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toApiError } from '@/api/errors'
import { withdrawWithGoogle } from '@/api/members'
import AsyncState from '@/components/common/AsyncState.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import NoticeBox from '@/components/common/NoticeBox.vue'
import { t } from '@/i18n'
import AuthLayout from '@/layouts/AuthLayout.vue'
import { homeOf } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { readGoogleResult } from '@/utils/googleLogin'
import { safeRedirect } from '@/utils/redirect'

// 구글 로그인 페이지에서 돌아오는 화면. 로그인하거나, 탈퇴하려고 본인을 확인한 것이면 탈퇴를 마친다.
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const errorMessage = ref('')
const back = ref({ name: 'login' })

onMounted(async () => {
  const result = readGoogleResult(route.hash)
  const { action, redirect, credential } = result ?? {}
  if (action === 'withdraw') {
    back.value = { name: 'me' }
  } else if (redirect) {
    back.value = { name: 'login', query: { redirect } }
  }
  if (result?.cancelled) {
    router.replace(back.value)
    return
  }
  await router.replace({ hash: '' }) // 토큰을 주소에서 지운다

  if (!credential) {
    errorMessage.value = t('error.INVALID_GOOGLE_TOKEN')
    return
  }
  try {
    if (action === 'withdraw') {
      await withdrawWithGoogle(credential)
      auth.clear()
      router.replace({ name: 'login', query: { withdrawn: '1' } })
    } else {
      await auth.loginWithGoogle(credential)
      router.replace(safeRedirect(redirect) ?? homeOf(auth))
    }
  } catch (error) {
    const { code, message } = toApiError(error)
    // 서버는 탈퇴를 마쳤는데 응답만 받지 못했을 수 있다.
    errorMessage.value =
      action === 'withdraw' && code === 'NETWORK_ERROR' ? t('withdraw.noResponse') : message
  }
})
</script>

<template>
  <AuthLayout :title="$t('page.googleLogin')" description="">
    <AsyncState :loading="!errorMessage">
      <div class="result">
        <NoticeBox tone="danger">{{ errorMessage }}</NoticeBox>
        <!-- replace: 돌아간 뒤 뒤로 가기를 눌러도 이 화면이 다시 나오지 않게 한다 -->
        <BaseButton block @click="router.replace(back)">{{ $t('googleLogin.back') }}</BaseButton>
      </div>
    </AsyncState>
  </AuthLayout>
</template>

<style scoped>
.result {
  display: grid;
  gap: 14px;
  margin-top: 24px;
}
</style>
