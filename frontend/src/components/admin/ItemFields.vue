<script setup>
import { computed, ref, watch } from 'vue'
import StatusJump from './StatusJump.vue'
import { LANGUAGES } from '@/i18n'
import FormField from '@/components/common/FormField.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { CATEGORIES, categoryLabel } from '@/constants/categories'
import { STATUS } from '@/constants/status'

// 물품 등록과 수정이 함께 쓰는 입력칸. 값은 utils/itemForm.js의 toItemForm 모양이다.
const form = defineModel({ type: Object, required: true })
defineProps({
  errors: { type: Object, required: true },
  editing: Boolean, // 수정 화면: 관리번호와 상태는 여기서 바꿀 수 없다
})

const INITIAL_STATUSES = ['AVAILABLE', 'REPAIR', 'LOST']

// 목록에 없는 분류로 저장된 물품은 그 값을 선택지에 더한다. 다른 분류를 골라도 남겨 두어 되돌릴 수 있다.
const savedCategory = ref('')
watch(
  () => form.value.categoryName,
  (name) => {
    if (name && !CATEGORIES.includes(name)) savedCategory.value = name
  },
  { immediate: true },
)
const categories = computed(() =>
  savedCategory.value ? [...CATEGORIES, savedCategory.value] : CATEGORIES,
)
</script>

<template>
  <div class="fields">
    <FormField v-if="!editing" v-slot="field" class="wide" :label="$t('translation.source')" required>
      <select v-model="form.sourceLocale" v-bind="field" class="input">
        <option v-for="lang in LANGUAGES" :key="lang.value" :value="lang.value">{{ lang.label }}</option>
      </select>
    </FormField>
    <FormField
      v-slot="field"
      :label="$t('item.managementCode')"
      required
      :error="errors.managementCode"
      :hint="editing ? $t('adminItem.codeReadonly') : $t('adminItem.codeUppercase')"
    >
      <input
        v-model.trim="form.managementCode"
        v-bind="field"
        class="input"
        maxlength="64"
        :placeholder="$t('adminItem.codeExample')"
        autocomplete="off"
        :readonly="editing"
      />
    </FormField>
    <FormField v-slot="field" :label="$t('item.name')" required :error="errors.name">
      <input
        v-model.trim="form.name"
        v-bind="field"
        class="input"
        maxlength="200"
        :placeholder="$t('item.name')"
        autocomplete="off"
      />
    </FormField>
    <FormField v-slot="field" :label="$t('item.category')">
      <select v-model="form.categoryName" v-bind="field" class="input">
        <option value="">{{ categoryLabel(null) }}</option>
        <option v-for="name in categories" :key="name" :value="name">{{ categoryLabel(name) }}</option>
      </select>
    </FormField>
    <div v-if="editing">
      <p class="status-label">{{ $t('adminItem.currentStatus') }}</p>
      <div class="status">
        <StatusBadge kind="item" :value="form.status" />
        <StatusJump target="status-title">{{ $t('itemStatus.title') }}</StatusJump>
      </div>
    </div>
    <FormField v-else v-slot="field" :label="$t('adminItem.initialStatus')">
      <select v-model="form.status" v-bind="field" class="input">
        <option v-for="status in INITIAL_STATUSES" :key="status" :value="status">
          {{ STATUS.item[status].label }}
        </option>
      </select>
    </FormField>
    <FormField
      v-slot="field"
      class="wide"
      :label="$t('item.description')"
      :error="errors.description"
    >
      <textarea
        v-model.trim="form.description"
        v-bind="field"
        class="input"
        rows="5"
        maxlength="2000"
        :placeholder="$t('adminItem.descriptionPlaceholder')"
      ></textarea>
    </FormField>
  </div>
</template>

<style scoped>
.fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.wide {
  grid-column: 1 / -1;
}

.status-label {
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 600;
}

.status {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  min-height: 44px;
  gap: 4px 12px;
}

.input:read-only:not(select) {
  background: var(--color-surface-soft);
  color: var(--color-muted);
}

@media (max-width: 720px) {
  .fields {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
