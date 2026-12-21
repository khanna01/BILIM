<script setup>
// 숫자 하나를 크게 보여 주는 카드
defineProps({
  label: { type: String, required: true },
  value: { type: Number, default: null }, // 아직 모르면 '-'
  unit: { type: String, default: null }, // 비우면 '건'
  tinted: Boolean, // 옅은 배경(S08)
})
</script>

<template>
  <div class="stat" :class="{ tinted }">
    <p class="label">{{ label }}</p>
    <p>
      <strong>{{ value ?? '-' }}</strong> <span class="unit">{{ unit ?? $t('common.caseUnit') }}</span>
    </p>
  </div>
</template>

<style scoped>
.stat {
  padding: 18px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.tinted {
  background: var(--color-info-soft);
}

.label,
.unit {
  color: var(--color-muted);
  font-size: 13px;
}

.unit {
  font-weight: 600;
}

strong {
  font-size: 28px;
  line-height: 1.5;
}

@media (max-width: 720px) {
  .stat {
    padding: 12px;
  }

  strong {
    font-size: 22px;
  }
}
</style>
