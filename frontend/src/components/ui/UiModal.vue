<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'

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
    <div class="fixed inset-0 z-40 flex items-start justify-center overflow-y-auto bg-slate-900/40 p-4 pt-[10vh] backdrop-blur-[2px]">
      <div
        role="dialog"
        aria-modal="true"
        :aria-label="props.title"
        class="w-full rounded-xl bg-white shadow-xl ring-1 ring-slate-200"
        :class="props.width === 'lg' ? 'max-w-2xl' : 'max-w-lg'"
      >
        <div class="flex items-center justify-between border-b border-slate-100 px-5 py-4">
          <h2 class="text-base font-semibold text-slate-900">{{ props.title }}</h2>
          <button class="rounded-md p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600" aria-label="Kapat" @click="emit('close')">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M6 18L18 6M6 6l12 12" /></svg>
          </button>
        </div>
        <div class="px-5 py-5">
          <slot />
        </div>
        <div v-if="$slots.footer" class="flex justify-end gap-2 rounded-b-xl border-t border-slate-100 bg-slate-50/60 px-5 py-3">
          <slot name="footer" />
        </div>
      </div>
    </div>
  </Teleport>
</template>
