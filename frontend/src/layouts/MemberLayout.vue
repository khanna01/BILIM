<script setup>
import { onMounted, onUnmounted, ref, watchPostEffect } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import ChatBot from '@/components/chat/ChatBot.vue'
import AppLogo from '@/components/common/AppLogo.vue'
import DisplaySettings from '@/components/common/DisplaySettings.vue'
import ProfileMenu from '@/components/member/ProfileMenu.vue'

const chatOpen = ref(false)
const route = useRoute()

// 언어나 글자 크기가 달라져도 목록 검색창이 헤더와 겹치지 않게 한다.
const header = ref(null)
const headerHeight = ref(0)
let observer
onMounted(() => {
  observer = new ResizeObserver(() => {
    headerHeight.value = header.value.offsetHeight
  })
  observer.observe(header.value)
})
onUnmounted(() => observer?.disconnect())

// 상세 화면의 신청 버튼은 카드 폭을 그대로 쓴다. 겹칠 때만 챗봇을 버튼 위로 올린다.
const content = ref(null)
watchPostEffect((onCleanup) => {
  if (chatOpen.value || !['item-detail', 'rental-detail'].includes(route.name)) return
  const main = content.value
  const chat = main?.querySelector(':scope > .toggle')
  if (!chat) return

  function placeChat() {
    // offsetTop은 translate를 적용하기 전의 고정 위치다.
    const gap = 8
    const top = chat.offsetTop
    const bottom = top + chat.offsetHeight
    const left = chat.offsetLeft
    let shift = 0
    for (const button of main.querySelectorAll('[data-avoid-chat].button, [data-avoid-chat] .button.block')) {
      const rect = button.getBoundingClientRect()
      if (rect.right + gap > left && rect.bottom + gap > top) {
        shift = Math.min(shift, rect.top - bottom - gap)
      }
    }
    chat.style.translate = shift < 0 ? `0 ${Math.floor(shift)}px` : ''
  }

  const resize = new ResizeObserver(placeChat)
  resize.observe(main)
  window.addEventListener('resize', placeChat)
  window.addEventListener('scroll', placeChat, { passive: true })
  onCleanup(() => {
    resize.disconnect()
    window.removeEventListener('resize', placeChat)
    window.removeEventListener('scroll', placeChat)
    chat.style.translate = ''
  })
})

const menus = [
  { path: '/items', label: 'page.items' },
  { path: '/rentals', label: 'page.rentals' },
  { path: '/me', label: 'page.myInfo' },
]
</script>

<template>
  <header ref="header" class="topbar">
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
      <DisplaySettings />
      <ProfileMenu />
    </div>
  </header>
  <main ref="content" class="content" :class="{ 'chat-open': chatOpen }" :style="{ '--header-height': headerHeight + 'px' }">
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

.util > :first-child {
  flex: none;
}

.content {
  --button-radius: var(--radius-pill);
  --badge-radius: var(--radius-pill);
  --radius-lg: 20px;
  position: relative;
  max-width: var(--content-width);
  margin: 0 auto;
  /* 끝까지 내리면 화면의 버튼이 오른쪽 아래 챗봇 버튼에 가리지 않게 아래를 비운다 */
  padding: 36px 32px 96px;
}

@media (min-width: 960px) {
  .content.chat-open {
    --catalog-columns: 3;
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
    margin: 6px 0 6px 16px;
  }

  .util {
    gap: 8px;
    max-width: calc(100% - 140px);
    margin: 6px 16px 6px auto;
  }

  /* 좁은 화면의 세 메뉴 */
  nav {
    order: 1;
    width: 100%;
    gap: 4px;
    overflow-x: auto;
    scrollbar-width: none;
    padding: 2px 12px 6px;
  }

  nav::-webkit-scrollbar {
    display: none;
  }

  nav a {
    flex: 1;
    justify-content: center;
    padding: 9px 6px;
    font-size: 14px;
    border: 0;
    border-radius: var(--radius-pill);
  }

  nav a.active {
    background: var(--color-primary-soft);
    color: var(--color-on-primary-soft);
  }

  .content {
    padding: 24px 16px 92px;
  }
}
</style>
