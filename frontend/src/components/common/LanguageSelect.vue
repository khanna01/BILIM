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
  display: flex;
  align-items: center;
  gap: 8px;
}

select {
  flex: 1;
  min-height: 40px;
  padding: 4px 8px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  font-size: 14px;
}
</style>
