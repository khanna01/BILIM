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
    <DisplaySettings class="settings" />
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
  gap: 36px;
  min-height: 68px;
  padding: 0 28px;
  border-bottom: 1px solid var(--color-border);
}

/* 지금 메뉴는 아래 경계선에 붙는 밑줄로 알린다 */
nav {
  display: flex;
  align-self: stretch;
  gap: 26px;
}

nav a {
  display: flex;
  align-items: center;
  border-block: 2px solid transparent;
  font-size: 15px;
}

nav a:hover {
  color: var(--color-primary);
}

nav a.active {
  border-bottom-color: var(--color-primary);
  color: var(--color-text);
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

/* 오른쪽 두 버튼은 가까이 둔다 */
.settings {
  margin-right: -20px;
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
    gap: 12px;
    min-height: 0;
    padding: 14px 16px 0;
    border-bottom: 0;
  }

  /* 바탕 위에 뜬 알약 하나에 메뉴를 담는다 */
  nav {
    order: 1;
    width: 100%;
    gap: 2px;
    padding: 5px;
    border-radius: 99px;
    background: var(--color-surface);
    box-shadow: 0 0 0 1px var(--color-panel-line);
  }

  nav a {
    flex: 1;
    justify-content: center;
    min-height: 40px;
    padding: 4px;
    border: 0;
    border-radius: 99px;
    color: var(--color-muted);
    font-weight: 600;
    line-height: 1.3;
    text-align: center;
  }

  nav a.active {
    background: var(--color-ink);
    color: var(--color-on-ink);
  }

  .settings {
    margin-right: -4px;
  }

  .settings > :deep(.toggle) {
    border-color: var(--color-panel-line);
    border-radius: 50%;
  }

  .content {
    padding: 24px 16px 92px;
  }
}
</style>
