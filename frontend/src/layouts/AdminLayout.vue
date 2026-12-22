<script setup>
import LogoutButton from '@/components/common/LogoutButton.vue'
import { watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import AppLogo from '@/components/common/AppLogo.vue'
import DisplaySettings from '@/components/common/DisplaySettings.vue'
import { useAdminCountsStore } from '@/stores/adminCounts'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const counts = useAdminCountsStore()
const route = useRoute()

const menus = [
  { path: '/admin', label: 'page.adminDashboard' },
  { path: '/admin/items', label: 'page.adminItems' },
  { path: '/admin/rentals', label: 'page.adminRentals' },
  { path: '/admin/returns', label: 'nav.returns' },
  { path: '/admin/overdue', label: 'page.adminOverdue' },
  { path: '/admin/members', label: 'page.adminMembers' },
]

// 다른 관리자나 회원이 바꿨을 수 있어 화면을 옮길 때마다 대기 건수를 새로 센다.
watch(() => route.path, counts.refresh, { immediate: true })

// 관리 현황(/admin)은 모든 관리자 경로의 앞부분이라 정확히 같을 때만 켠다.
function isActive(path) {
  return path === '/admin' ? route.path === path : route.path.startsWith(path)
}

</script>

<template>
  <header class="topbar">
    <RouterLink to="/admin" class="brand-link"><AppLogo /></RouterLink>
    <span class="role">{{ $t('nav.adminRole') }}</span>
    <div class="util">
      <span v-if="auth.user" class="user muted">{{ auth.user.name }}</span>
      <DisplaySettings />
      <LogoutButton />
    </div>
  </header>
  <div class="workspace">
    <nav :aria-label="$t('nav.admin')">
      <RouterLink
        v-for="menu in menus"
        :key="menu.path"
        :to="menu.path"
        :class="{ active: isActive(menu.path) }"
      >
        <span>{{ $t(menu.label) }}</span>
        <span v-if="menu.path === '/admin/returns' && counts.pendingReturns" class="count-badge"
              :class="{ multiple: counts.pendingReturns > 9 }"
              :aria-label="String(counts.pendingReturns)">
          {{ counts.pendingReturns > 99 ? '99+' : counts.pendingReturns }}
        </span>
      </RouterLink>
    </nav>
    <main>
      <RouterView />
    </main>
  </div>
</template>

<style scoped>
.topbar {
  position: sticky;
  top: 0;
  z-index: 15;
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 60px;
  padding: 10px 24px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface);
}

.brand-link {
  display: flex;
  flex: none;
  align-items: center;
}

.role {
  flex: none;
  padding: 3px 8px;
  border-radius: var(--radius-sm);
  background: var(--color-gray-soft);
  color: var(--color-gray);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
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

.user {
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workspace {
  display: grid;
  grid-template-columns: 216px minmax(0, 1fr);
  min-height: calc(100vh - 60px);
}

nav {
  position: sticky;
  top: 60px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  height: calc(100vh - 60px);
  overflow-y: auto;
  padding: 16px 12px;
  border-right: 1px solid var(--color-border);
  background: var(--color-sidebar);
}

nav a {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 9px 12px;
  border-radius: var(--radius);
  color: var(--color-muted);
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  transition:
    background-color var(--ease),
    color var(--ease);
}

nav a:hover {
  background: var(--color-surface-soft);
  color: var(--color-text);
}

nav a.active {
  background: var(--color-primary-soft);
  color: var(--color-on-primary-soft);
  font-weight: 600;
}

.count-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  border-radius: 99px;
  background: var(--color-primary);
  color: var(--color-on-accent);
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1;
}

main {
  width: 100%;
  max-width: 1200px;
  padding: 32px 32px 56px;
}

@media (prefers-reduced-motion: reduce) {
  nav a {
    transition: none;
  }
}

/* 표가 카드로 바뀌면 상세와 이용 상태 관리 버튼의 크기를 맞춘다. */
@media (max-width: 920px) {
  main :deep(td.action .button),
  main :deep(.member-status > .actions .button) {
    min-width: 96px;
    max-width: 100%;
    min-height: 44px;
    padding: 8px 14px;
    font-size: 15px;
    line-height: 1.4;
    white-space: normal;
    overflow-wrap: anywhere;
  }
}

@media (max-width: 720px) {
  .topbar {
    /* 언어에 따라 버튼 글자가 길어져 한 줄에 안 들어가면 다음 줄 오른쪽에 놓는다 */
    flex-wrap: wrap;
    gap: 10px;
    min-height: 56px;
    padding: 10px 16px;
  }

  .util {
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: 8px;
  }

  .workspace {
    display: block;
    min-height: 0;
  }

  nav {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    position: static;
    height: auto;
    gap: 4px;
    padding: 6px 10px 10px;
    border-right: 0;
    border-bottom: 1px solid var(--color-border);
  }

  nav a {
    justify-content: center;
    padding: 6px 2px;
    gap: 3px;
    font-size: 13px;
    min-height: 42px;
    white-space: normal;
    overflow-wrap: anywhere;
    text-align: center;
  }

  /* 글자는 열 중앙에 두고 숫자는 오른쪽에 붙인다. 폭이 부족할 때만 양옆을 줄인다. */
  nav a:has(.count-badge) {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
    gap: 6px;
  }

  nav a:has(.count-badge) > :first-child { grid-column: 2; }
  .count-badge { justify-self: start; white-space: nowrap; padding-inline: 4px; }

  /* 매우 좁거나 건수가 길면 글자 아래로 옮겨 이웃 메뉴와 겹치지 않게 한다. */
  @media (max-width: 319px) {
    nav a:has(.count-badge) { display: flex; flex-direction: column; gap: 2px; }
  }
  @media (max-width: 359px) {
    nav a:has(.count-badge.multiple) { display: flex; flex-direction: column; gap: 2px; }
  }

  main {
    padding: 24px 16px 40px;
  }
}
</style>
