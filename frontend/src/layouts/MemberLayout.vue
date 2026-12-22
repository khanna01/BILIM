<script setup>
import { ref } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import ChatBot from '@/components/chat/ChatBot.vue'
import AppLogo from '@/components/common/AppLogo.vue'
import DisplaySettings from '@/components/common/DisplaySettings.vue'
import ProfileMenu from '@/components/member/ProfileMenu.vue'
import { useAuthStore } from '@/stores/auth'

const chatOpen = ref(false)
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
    <RouterLink to="/items" class="brand-link"><AppLogo /></RouterLink>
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
    <div class="util">
      <span v-if="auth.user" class="user muted">{{ $t('nav.userName', { name: auth.user.name }) }}</span>
      <DisplaySettings />
      <ProfileMenu />
    </div>
  </header>
  <main class="content" :class="{ 'item-detail': route.name === 'item-detail', 'chat-open': chatOpen }">
    <RouterView />
    <ChatBot v-model:open="chatOpen" />
  </main>
</template>

<style scoped>
.topbar {
  position: sticky;
  top: 0;
  z-index: 15;
  display: flex;
  align-items: center;
  gap: 32px;
  min-height: 60px;
  padding: 0 28px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface);
}

.brand-link {
  display: flex;
  flex: none;
  align-items: center;
}

/* 지금 메뉴는 아래 경계선에 붙는 밑줄로 알린다 */
nav {
  display: flex;
  align-self: stretch;
  gap: 24px;
}

nav a {
  display: flex;
  align-items: center;
  border-block: 2px solid transparent;
  color: var(--color-muted);
  font-size: 15px;
  font-weight: 500;
  white-space: nowrap;
  transition:
    color var(--ease),
    border-color var(--ease);
}

nav a:hover {
  color: var(--color-text);
}

nav a.active {
  border-bottom-color: var(--color-primary);
  color: var(--color-text);
  font-weight: 600;
}

.util {
  display: flex;
  flex: 0 1 auto;
  align-items: center;
  gap: 10px;
  min-width: 0;
  margin-left: auto;
}

.util > :not(.user) {
  flex: none;
}

/* 남는 폭만 쓰고 넘치면 줄인다. 긴 이름이 오른쪽 버튼을 밀지 않게 한다 */
.user {
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.content {
  position: relative;
  max-width: var(--content-width);
  margin: 0 auto;
  /* 끝까지 내리면 화면의 버튼이 오른쪽 아래 챗봇 버튼에 가리지 않게 아래를 비운다 */
  padding: 36px 32px 96px;
}

.item-detail > :deep(.toggle) {
  position: absolute;
  inset: 36px 32px auto auto;
  width: 44px;
  height: 44px;
  z-index: 1;
}

@media (min-width: 960px) {
  .content.chat-open {
    --catalog-columns: 2;
    margin-right: 408px;
  }
}

@media (prefers-reduced-motion: reduce) {
  nav a {
    transition: none;
  }
}

@media (max-width: 720px) {
  .topbar {
    flex-wrap: wrap;
    gap: 0;
    min-height: 0;
    padding: 0;
  }

  .brand-link {
    margin: 10px 0 10px 16px;
  }

  .util {
    gap: 8px;
    margin: 10px 16px 10px auto;
  }

  /* 좁은 화면의 세 메뉴 */
  nav {
    order: 1;
    width: 100%;
    gap: 4px;
    overflow-x: auto;
    scrollbar-width: none;
    padding: 4px 12px 10px;
  }

  nav::-webkit-scrollbar {
    display: none;
  }

  nav a {
    flex: 1;
    justify-content: center;
    padding: 10px 6px;
    font-size: 14px;
    border: 0;
    border-radius: 99px;
  }

  nav a.active {
    background: var(--color-primary-soft);
    color: var(--color-on-primary-soft);
  }

  .item-detail > :deep(.toggle) {
    inset: 24px 16px auto auto;
  }

  .content {
    padding: 24px 16px 92px;
  }
}
</style>
