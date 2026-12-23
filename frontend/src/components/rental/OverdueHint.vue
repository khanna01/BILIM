<template>
  <p class="overdue-hint" role="status">
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
      stroke-width="2" stroke-linecap="round" aria-hidden="true">
      <circle cx="12" cy="12" r="9" /><path d="M12 8v5m0 3h.01" />
    </svg>
    <span>{{ $t('myInfo.overdueHint') }}
      <RouterLink :to="{ name: 'rentals' }">{{ $t('myInfo.toRentals') }} →</RouterLink>
    </span>
  </p>
</template>

<style scoped>
.overdue-hint { display: flex; align-items: flex-start; gap: 8px; font-size: 14px; line-height: 1.6; }
svg { flex: none; margin-top: 2px; color: var(--color-warning); }
a { display: inline-block; white-space: nowrap; color: var(--color-primary); font-weight: 600; text-decoration: underline; text-underline-offset: 3px; }
@media (max-width: 480px) {
  a { display: block; width: fit-content; margin-top: 2px; }
}
</style>
