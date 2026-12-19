<template>
  <span class="logo">
    <svg viewBox="0 0 34 34" width="34" height="34" aria-hidden="true">
      <rect width="34" height="34" rx="8" />
      <path d="M12 11v12h10V11M12 17h10" fill="none" stroke="currentColor" stroke-width="2.6" />
    </svg>
    {{ $t('app.name') }}
  </span>
</template>

<style scoped>
.logo {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  color: var(--color-primary);
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.04em;
  white-space: nowrap;
}

rect {
  fill: var(--color-logo);
}
</style>
