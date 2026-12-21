<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { fetchGoogleClientId } from '@/api/auth'
import BaseButton from '@/components/common/BaseButton.vue'
import { goToGoogle } from '@/utils/googleLogin'

// 누르면 구글 로그인 페이지로 이동한다. 돌아온 뒤의 처리는 GoogleLoginView가 한다.
// 서버에 구글 앱 ID를 설정하지 않았으면 버튼 대신 slot을 보여 준다. slot이 없으면 아무것도 보이지 않는다.
const props = defineProps({
  action: { type: String, default: 'login' }, // login | withdraw
  label: { type: String, required: true },
  redirect: { type: String, default: null }, // 로그인한 뒤 갈 주소
})

const clientId = ref(null)
const unavailable = ref(false)
const leaving = ref(false)

onMounted(async () => {
  try {
    clientId.value = await fetchGoogleClientId()
  } catch {
    // 이메일 로그인은 그대로 쓸 수 있으므로 오류 대신 버튼을 숨긴다.
  }
  unavailable.value = !clientId.value
})

function go() {
  leaving.value = true
  goToGoogle({ clientId: clientId.value, action: props.action, redirect: props.redirect })
}

// 구글 화면에서 뒤로 가기를 누르면 브라우저가 떠나기 전 상태를 그대로 되살린다. 버튼을 다시 누를 수 있게 한다.
function onPageShow() {
  leaving.value = false
}
onMounted(() => window.addEventListener('pageshow', onPageShow))
onBeforeUnmount(() => window.removeEventListener('pageshow', onPageShow))
</script>

<template>
  <BaseButton v-if="clientId" block :disabled="leaving" @click="go">
    <!-- 구글 로고는 색과 모양을 바꾸면 안 된다(Google 브랜드 가이드) -->
    <svg class="logo" viewBox="0 0 48 48" aria-hidden="true">
      <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z" />
      <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z" />
      <path fill="#FBBC05" d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z" />
      <path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z" />
    </svg>
    {{ label }}
  </BaseButton>
  <slot v-else-if="unavailable" />
</template>

<style scoped>
.logo {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  margin-right: 10px;
}
</style>
