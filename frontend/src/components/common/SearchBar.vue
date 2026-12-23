<script setup>
import BaseButton from './BaseButton.vue'

// 검색어 입력과 검색 버튼. 상태 선택 같은 추가 조건은 슬롯에 넣는다.
const keyword = defineModel({ type: String, default: '' })
defineProps({
  placeholder: { type: String, default: '' },
  primary: Boolean, // 검색이 화면의 주된 동작일 때
})
defineEmits(['search'])
</script>

<template>
  <form class="search" role="search" @submit.prevent="$emit('search')">
    <slot name="before" />
    <input
      v-model.trim="keyword"
      class="input"
      type="search"
      :placeholder="placeholder || $t('common.keyword')"
      :aria-label="placeholder || $t('common.keyword')"
    />
    <slot />
    <BaseButton type="submit" :variant="primary ? 'primary' : 'secondary'">{{ $t('common.search') }}</BaseButton>
  </form>
</template>

<style scoped>
.search {
  display: flex;
  gap: 8px;
}

.search :slotted(select) {
  width: auto;
  min-width: 120px;
  max-width: 200px;
  flex: none;
}

@media (max-width: 720px) {
  .search {
    flex-wrap: wrap;
  }

  .search > input {
    flex: 1 0 100%;
  }

  .search :slotted(select) {
    flex: 1;
  }
}
</style>
