<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import BaseButton from './BaseButton.vue'
import BaseModal from './BaseModal.vue'

defineProps({ menu: Boolean })
const emit = defineEmits(['open'])
const auth = useAuthStore()
const router = useRouter()
const open = ref(false)
const busy = ref(false)

function ask() {
  emit('open')
  open.value = true
}

async function confirm() {
  if (busy.value) return
  busy.value = true
  try {
    await auth.logout()
    open.value = false
    await router.replace({ name: 'login' })
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <button v-if="menu" type="button" aria-haspopup="dialog" @click="ask">{{ $t('nav.logout') }}</button>
  <BaseButton v-else aria-haspopup="dialog" @click="ask">{{ $t('nav.logout') }}</BaseButton>
  <Teleport to="body">
    <BaseModal v-model="open" :busy="busy" :title="$t('ui.logoutConfirm')">
      <template #footer>
        <BaseButton autofocus :disabled="busy" @click="open = false">{{ $t('common.cancel') }}</BaseButton>
        <BaseButton variant="primary" :loading="busy" @click="confirm">{{ $t('nav.logout') }}</BaseButton>
      </template>
    </BaseModal>
  </Teleport>
</template>
