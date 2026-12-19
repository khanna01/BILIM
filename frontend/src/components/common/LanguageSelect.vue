<script setup>
import { AUTO, language, LANGUAGES } from '@/i18n'

// 화면 언어 선택. 고르면 바로 바뀌고 이 브라우저에 저장된다.
// 다른 언어 화면에서도 찾을 수 있도록 글자 대신 지구본 그림을 앞에 둔다.
</script>

<template>
  <label class="language">
    <svg viewBox="0 0 20 20" width="18" height="18" aria-hidden="true">
      <g fill="none" stroke="currentColor" stroke-width="1.5">
        <circle cx="10" cy="10" r="8" />
        <ellipse cx="10" cy="10" rx="3.5" ry="8" />
        <path d="M2 10h16" />
      </g>
    </svg>
    <select v-model="language" :aria-label="$t('language.label')">
      <option :value="AUTO">{{ $t('language.auto') }}</option>
      <option v-for="{ value, label } in LANGUAGES" :key="value" :value="value" :lang="value">
        {{ label }}
      </option>
    </select>
  </label>
</template>

<style scoped>
.language {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 6px;
  color: var(--color-muted);
}

select {
  max-width: 150px;
  min-height: 36px;
  padding: 4px 6px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  font-size: 13px;
}

/* 가장 긴 선택지(자동)에 맞춰 넓어져 좁은 상단 메뉴를 밀어내지 않게 한다 */
@media (max-width: 720px) {
  select {
    max-width: 100px;
  }
}
</style>
