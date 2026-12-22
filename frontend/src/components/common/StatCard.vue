<script setup>
// 숫자 하나를 크게 보여 주는 카드
defineProps({
  label: { type: String, required: true },
  value: { type: Number, default: null }, // 아직 모르면 '-'
  unit: { type: String, default: null }, // 비우면 '건'
  tinted: Boolean, // 옅은 배경(S08)
  plain: Boolean, // 상자 없이 이름과 숫자만(S03)
  alert: Boolean, // 눈에 띄어야 하는 숫자(연체)
  interactive: Boolean, // 링크 등 눌러서 이동하는 카드
})
</script>

<template>
  <div class="stat" :class="{ tinted, plain, alert, interactive }">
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
  box-shadow: var(--shadow-sm);
  transition:
    border-color var(--ease),
    background-color var(--ease),
    box-shadow var(--ease);
}

.stat:not(.plain) {
  display: flex;
  flex-direction: column;
}

/* 같은 줄에서 라벨이 여러 줄이어도 건수는 아래에 맞춘다. */
.stat:not(.plain) .label {
  margin-bottom: auto;
}

.tinted {
  background: var(--color-surface-soft);
}

.interactive:hover {
  border-color: var(--color-field);
  background: var(--color-surface-soft);
}

.label,
.unit {
  color: var(--color-muted);
  font-size: 13px;
}

.stat > p:last-child {
  flex: none;
  white-space: nowrap;
}

.unit {
  font-weight: 600;
}

strong {
  font-size: 28px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
  line-height: 1.4;
}

.plain {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  padding: 0;
  border: 0;
  background: none;
  box-shadow: none;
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
