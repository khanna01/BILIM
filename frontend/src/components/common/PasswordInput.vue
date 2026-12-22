<script setup>
import { ref } from 'vue'

defineOptions({ inheritAttrs: false })
const password = defineModel({ type: String, required: true })
const visible = ref(false)
</script>

<template>
  <div class="password">
    <input v-model="password" v-bind="$attrs" :type="visible ? 'text' : 'password'" />
    <button type="button" :aria-label="visible ? $t('auth.hidePassword') : $t('auth.showPassword')" :aria-controls="$attrs.id" @click="visible = !visible">
      <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true">
        <path d="M2 12Q12 -3 22 12Q12 27 2 12Z" />
        <circle cx="12" cy="12" r="3" />
        <path v-if="visible" d="M3 3l18 18" />
      </svg>
    </button>
  </div>
</template>

<style scoped>
.password {
  position: relative;
}

input {
  padding-right: 48px;
}

input::-ms-reveal {
  display: none;
}

button {
  position: absolute;
  inset: 2px 2px 2px auto;
  width: 44px;
  display: grid;
  place-items: center;
  color: var(--color-primary);
  background: transparent;
  border: 0;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

input[aria-invalid="true"] { border-color: var(--color-danger); }
input[aria-invalid="true"]:focus { outline-color: var(--color-danger); box-shadow: 0 0 0 2px var(--color-danger-soft); }
</style>
