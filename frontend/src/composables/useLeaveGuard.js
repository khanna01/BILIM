import { onMounted, onUnmounted } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate } from 'vue-router'
import { t } from '@/i18n'

// 저장하지 않은 입력이 있을 때 화면을 떠나기 전에 묻는다. isDirty는 지금 입력이 처음과 다른지 알려 주는 함수
//   useLeaveGuard(() => form.value.name !== saved.name)
export function useLeaveGuard(isDirty) {
  const confirmLeave = () => !isDirty() || window.confirm(t('leaveConfirm'))

  // 로그아웃이나 세션 만료로 로그인 화면에 갈 때는 남아도 저장할 수 없으므로 묻지 않는다.
  // server-error는 나가겠다고 답한 뒤 다음 화면을 받지 못했을 때 가는 곳이라 다시 묻지 않는다.
  onBeforeRouteLeave((to) => ['login', 'server-error'].includes(to.name) || confirmLeave())
  // 같은 화면에서 다른 물품으로 옮길 때만 묻는다. 주소의 쿼리만 바뀌면 입력은 그대로다.
  onBeforeRouteUpdate((to, from) => to.path === from.path || confirmLeave())

  // 새로고침과 탭 닫기. 문구는 브라우저가 정한다.
  function onBeforeUnload(event) {
    if (isDirty()) event.preventDefault()
  }
  onMounted(() => window.addEventListener('beforeunload', onBeforeUnload))
  onUnmounted(() => window.removeEventListener('beforeunload', onBeforeUnload))
}
