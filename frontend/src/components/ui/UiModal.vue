<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import Icon from '../Icon.vue'

const props = withDefaults(defineProps<{ title: string; width?: 'md' | 'lg' }>(), { width: 'md' })
const emit = defineEmits<{ close: [] }>()

function onKey(event: KeyboardEvent) {
  if (event.key === 'Escape') emit('close')
}
onMounted(() => document.addEventListener('keydown', onKey))
onBeforeUnmount(() => document.removeEventListener('keydown', onKey))
</script>

<template>
  <Teleport to="body">
    <div class="modal-backdrop" @click.self="emit('close')">
      <div role="dialog" aria-modal="true" :aria-label="props.title" class="modal-panel" :class="props.width === 'lg' ? 'max-w-2xl' : 'max-w-lg'">
        <div class="mb-5 flex items-start justify-between gap-4">
          <h2 class="modal-title">{{ props.title }}</h2>
          <button class="icon-btn -mr-2 -mt-1" aria-label="Kapat" @click="emit('close')">
            <Icon name="close" class="h-5 w-5" />
          </button>
        </div>
        <slot />
        <div v-if="$slots.footer" class="mt-6 flex justify-end gap-2">
          <slot name="footer" />
        </div>
      </div>
    </div>
  </Teleport>
</template>
