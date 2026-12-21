<script setup lang="ts">
import { useToast } from '@/composables/useToast'
import AppIcon from './AppIcon.vue'

const { toasts, dismiss } = useToast()
</script>

<template>
  <div class="pointer-events-none fixed bottom-4 right-4 z-50 flex w-80 flex-col gap-2" aria-live="polite">
    <div
      v-for="toast in toasts"
      :key="toast.id"
      class="pointer-events-auto flex items-start gap-3 rounded-lg bg-white p-3 text-sm shadow-lg ring-1 ring-slate-200"
    >
      <span
        class="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-white"
        :class="{ 'bg-status-good': toast.kind === 'success', 'bg-status-critical': toast.kind === 'error', 'bg-brand-600': toast.kind === 'info' }"
      >
        <AppIcon :name="toast.kind === 'success' ? 'check' : toast.kind === 'error' ? 'x' : 'info'" :size="12" />
      </span>
      <p class="flex-1 text-slate-700">{{ toast.message }}</p>
      <button class="text-slate-400 hover:text-slate-600" aria-label="Kapat" @click="dismiss(toast.id)">
        <AppIcon name="x" :size="14" />
      </button>
    </div>
  </div>
</template>
