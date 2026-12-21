<script setup>
// 숫자 하나를 크게 보여 주는 카드
defineProps({
  label: { type: String, required: true },
  value: { type: Number, default: null }, // 아직 모르면 '-'
  unit: { type: String, default: null }, // 비우면 '건'
  tinted: Boolean, // 옅은 배경(S08)
  plain: Boolean, // 상자 없이 이름과 숫자만(S03)
  alert: Boolean, // 눈에 띄어야 하는 숫자(연체)
})
</script>

<template>
  <div class="stat" :class="{ tinted, plain, alert }">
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

.plain {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  padding: 0;
  border: 0;
  background: none;
}

.plain .label {
  font-size: 15px;
}

.plain strong {
  font-size: 17px;
}

.alert :is(.label, strong, .unit) {
  color: var(--color-danger);
}

@media (max-width: 720px) {
  .stat:not(.plain) {
    padding: 12px;
  }

  .stat:not(.plain) strong {
    font-size: 22px;
  }

  .plain {
    flex-direction: column;
    align-items: center;
    gap: 0;
    text-align: center;
  }

  .plain .label {
    font-size: 13px;
  }
}
</style>
