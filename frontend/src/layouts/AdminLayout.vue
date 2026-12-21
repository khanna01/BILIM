<script setup>
import { ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import AppLogo from '@/components/common/AppLogo.vue'
import BaseButton from '@/components/common/BaseButton.vue'
import DisplaySettings from '@/components/common/DisplaySettings.vue'
import { useAdminCountsStore } from '@/stores/adminCounts'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const counts = useAdminCountsStore()
const route = useRoute()
const router = useRouter()
const loggingOut = ref(false)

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

async function logout() {
  loggingOut.value = true
  await auth.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <header class="topbar">
    <RouterLink to="/admin"><AppLogo /></RouterLink>
    <span class="role">{{ $t('nav.adminRole') }}</span>
    <span v-if="auth.user" class="user muted">{{ auth.user.name }}</span>
    <DisplaySettings />
    <BaseButton :loading="loggingOut" @click="logout">{{ $t('nav.logout') }}</BaseButton>
  </header>
  <div class="workspace">
    <nav :aria-label="$t('nav.admin')">
      <p class="muted">WORKSPACE</p>
      <RouterLink
        v-for="menu in menus"
        :key="menu.path"
        :to="menu.path"
        :class="{ active: isActive(menu.path) }"
      >
        {{ $t(menu.label) }}
        <template v-if="menu.path === '/admin/returns' && counts.pendingReturns">
          {{ counts.pendingReturns }}
        </template>
      </RouterLink>
    </nav>
    <main>
      <RouterView />
    </main>
  </div>
</template>

<style scoped>
.topbar {
  display: flex;
  align-items: center;
  gap: 16px;
  min-height: 84px;
  padding: 12px 28px;
  border-bottom: 1px solid var(--color-border);
}

.role {
  padding: 3px 9px;
  border-radius: var(--radius-sm);
  background: var(--color-gray-soft);
  color: var(--color-gray);
  font-size: 12px;
  font-weight: 700;
}

.user {
  min-width: 0;
  margin-left: auto;
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workspace {
  display: grid;
  grid-template-columns: 164px minmax(0, 1fr);
  min-height: calc(100vh - 85px);
}

nav {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 24px 12px;
  border-right: 1px solid var(--color-border);
  background: light-dark(var(--color-surface-soft), var(--color-surface));
}

nav p {
  padding: 0 14px 8px;
  font-size: 12px;
}

nav a {
  padding: 8px 14px;
  border-radius: var(--radius);
  font-size: 14px;
  white-space: nowrap;
}

nav a:hover {
  background: var(--color-primary-soft);
}

nav a.active {
  background: var(--color-primary-soft);
  color: var(--color-on-primary-soft);
  font-weight: 700;
}

main {
  width: 100%;
  max-width: 1200px;
  padding: 34px 32px 56px;
}

@media (max-width: 720px) {
  .topbar {
    /* 언어에 따라 버튼 글자가 길어져 한 줄에 안 들어가면 다음 줄 오른쪽에 놓는다 */
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: 10px;
    min-height: 64px;
    padding: 10px 16px;
  }

  .workspace {
    display: block;
  }

  /* 메뉴를 위로 올리고 한 줄에 세 개씩 놓는다 */
  nav {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 4px;
    padding: 8px 12px;
    border-right: 0;
    border-bottom: 1px solid var(--color-border);
  }

  nav a {
    padding: 8px 4px;
    text-align: center;
  }

  nav p {
    display: none;
  }

  main {
    padding: 24px 16px 40px;
  }
}
</style>
