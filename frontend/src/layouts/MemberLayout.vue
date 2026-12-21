<script setup>
import { RouterLink, RouterView, useRoute } from 'vue-router'
import ChatBot from '@/components/chat/ChatBot.vue'
import AppLogo from '@/components/common/AppLogo.vue'
import DisplaySettings from '@/components/common/DisplaySettings.vue'
import ProfileMenu from '@/components/member/ProfileMenu.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()

const menus = [
  { path: '/items', label: 'page.items' },
  { path: '/rentals', label: 'page.rentals' },
  { path: '/me', label: 'page.myInfo' },
]
</script>

<template>
  <header class="topbar">
    <RouterLink to="/items"><AppLogo /></RouterLink>
    <nav :aria-label="$t('nav.member')">
      <!-- 상세 화면(/items/3)에서도 메뉴가 켜져 있도록 경로 앞부분으로 판단한다 -->
      <RouterLink
        v-for="menu in menus"
        :key="menu.path"
        :to="menu.path"
        :class="{ active: route.path.startsWith(menu.path) }"
      >
        {{ $t(menu.label) }}
      </RouterLink>
    </nav>
    <span v-if="auth.user" class="user muted">{{ $t('nav.userName', { name: auth.user.name }) }}</span>
    <DisplaySettings />
    <ProfileMenu />
  </header>
  <main class="content">
    <RouterView />
  </main>
  <ChatBot />
</template>

<style scoped>
.topbar {
  display: flex;
  align-items: center;
  gap: 28px;
  min-height: 78px;
  padding: 12px 28px;
  border-bottom: 1px solid var(--color-border);
}

nav {
  display: flex;
  gap: 8px;
}

nav a {
  padding: 8px 15px;
  border-radius: var(--radius);
  font-size: 14px;
}

nav a:hover {
  background: var(--color-surface-soft);
}

nav a.active {
  background: var(--color-nav-active);
  color: var(--color-primary);
  font-weight: 700;
}

/* 남는 폭만 쓰고 넘치면 줄인다. 긴 이름이 오른쪽 버튼을 다음 줄로 밀지 않게 한다 */
.user {
  flex: 1 1 0;
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  text-align: right;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.content {
  max-width: var(--content-width);
  margin: 0 auto;
  /* 끝까지 내리면 화면의 버튼이 오른쪽 아래 챗봇 버튼에 가리지 않게 아래를 비운다 */
  padding: 36px 32px 96px;
}

@media (max-width: 720px) {
  .topbar {
    flex-wrap: wrap;
    gap: 4px 16px;
    padding: 10px 16px;
  }

  nav {
    order: 3;
    width: 100%;
    gap: 4px;
  }

  nav a {
    flex: 1;
    padding: 9px 4px;
    text-align: center;
  }

  .content {
    padding: 24px 16px 92px;
  }
}
</style>
