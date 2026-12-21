<script setup lang="ts">
import { computed, ref } from 'vue'
import UiButton from './UiButton.vue'
import UiModal from './UiModal.vue'

const props = withDefaults(
  defineProps<{
    title: string
    message: string
    confirmLabel?: string
    danger?: boolean
    requireText?: string
    loading?: boolean
  }>(),
  { confirmLabel: 'Onayla', danger: false, requireText: undefined, loading: false }
)
const emit = defineEmits<{ confirm: []; cancel: [] }>()
const typed = ref('')
const allowed = computed(() => !props.requireText || typed.value.trim() === props.requireText)
</script>

<template>
  <UiModal :title="props.title" @close="emit('cancel')">
    <p class="text-sm leading-6 text-gray-600">{{ props.message }}</p>
    <div v-if="props.requireText" class="mt-4">
      <label class="label">Onaylamak için <span class="font-mono font-semibold text-gray-900">{{ props.requireText }}</span> yazın</label>
      <input v-model="typed" class="input" autocomplete="off" />
    </div>
    <template #footer>
      <UiButton variant="secondary" @click="emit('cancel')">Vazgeç</UiButton>
      <UiButton :variant="props.danger ? 'danger' : 'primary'" :disabled="!allowed" :loading="props.loading" @click="emit('confirm')">
        {{ props.confirmLabel }}
      </UiButton>
    </template>
  </UiModal>
</template>
