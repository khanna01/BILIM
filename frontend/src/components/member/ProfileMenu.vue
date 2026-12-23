<script setup>
import LogoutButton from '@/components/common/LogoutButton.vue'
import { onBeforeUnmount, onMounted, ref, useId, useTemplateRef } from 'vue'
import { RouterLink } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import ProfileAvatar from './ProfileAvatar.vue'

// 회원 화면 오른쪽 위의 프로필 사진과 메뉴. 여닫는 방식은 DisplaySettings와 같다.
const auth = useAuthStore()

const open = ref(false)
const root = useTemplateRef('root')
const button = useTemplateRef('button')
const panelId = useId()

// 메뉴가 사라져도 키보드 위치를 잃지 않게 버튼으로 돌려놓는다.
function close() {
  if (!open.value) return
  open.value = false
  button.value.focus()
}

// 메뉴 밖을 누르거나 Tab으로 벗어나면 닫는다. 로그아웃 직후에는 root가 없을 수 있다.
function closeIfOutside(target) {
  if (target && !root.value?.contains(target)) open.value = false
}
const onPointerDown = (event) => closeIfOutside(event.target)

onMounted(() => document.addEventListener('pointerdown', onPointerDown))
onBeforeUnmount(() => document.removeEventListener('pointerdown', onPointerDown))

</script>

<template>
  <!-- 로그아웃하는 순간 user가 비므로 확인한 뒤 그린다 -->
  <div
    v-if="auth.user"
    ref="root"
    class="profile"
    @keydown.esc="close"
    @focusout="closeIfOutside($event.relatedTarget)"
  >
    <button
      ref="button"
      type="button"
      class="toggle"
      :aria-label="$t('nav.profileMenu', { name: auth.user.name })"
      :aria-expanded="open"
      :aria-controls="panelId"
      @click="open = !open"
    >
      <span class="user muted">{{ $t('nav.userName', { name: auth.user.name }) }}</span>
      <ProfileAvatar :name="auth.user.name" :url="auth.user.profileImageUrl" />
    </button>
    <div v-show="open" :id="panelId" class="panel">
      <strong class="account">{{ $t('nav.userName', { name: auth.user.name }) }}</strong>
      <RouterLink :to="{ name: 'rentals' }" @click="close">{{ $t('page.rentals') }}</RouterLink>
      <!-- edit이 있으면 내 정보 화면이 수정 창을 바로 연다 -->
      <RouterLink :to="{ name: 'me', query: { edit: '1' } }" @click="close">
        {{ $t('myInfo.edit') }}
      </RouterLink>
      <LogoutButton menu @open="close" />
    </div>
  </div>
</template>

<style scoped>
.profile {
  position: relative;
  min-width: 54px;
}

.toggle {
  display: flex;
  align-items: center;
  gap: 8px;
  max-width: 100%;
  padding: 0 0 0 10px;
  border: 0;
  border-radius: var(--radius-pill);
  background: none;
  cursor: pointer;
  transition: box-shadow var(--ease);
}

.user {
  max-width: 16ch;
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.toggle:hover,
.toggle[aria-expanded='true'] {
  box-shadow: 0 0 0 2px var(--color-border);
}

.panel {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 10;
  display: grid;
  width: max-content;
  min-width: 160px;
  max-width: calc(100vw - 48px);
  padding: 6px;
  border: 1px solid var(--color-raised-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface-raised);
  box-shadow: var(--shadow-md);
}

.panel > :deep(*) {
  padding: 10px 12px;
  border: 0;
  border-radius: var(--radius);
  background: none;
  font-size: 14px;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--ease),
    color var(--ease);
}

.panel > :deep(:hover) {
  background: var(--color-surface-soft);
}

.account { display: none; }

@media (max-width: 720px) {
  .profile { min-width: 0; }
  .user { display: none; }
  .toggle { min-width: 44px; min-height: 44px; padding: 0; justify-content: center; }
  .panel > .account {
    display: block;
    overflow-wrap: anywhere;
    cursor: default;
    font-weight: 700;
    border-bottom: 1px solid var(--color-border);
    border-radius: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .toggle,
  .panel > :deep(*) {
    transition: none;
  }
}
</style>
