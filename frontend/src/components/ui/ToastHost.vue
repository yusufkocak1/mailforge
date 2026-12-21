<script setup lang="ts">
import { useToast } from '@/composables/useToast'
import Icon from '../Icon.vue'

const { toasts, dismiss } = useToast()

const styles = {
  success: { accent: 'bg-emerald-500', icon: 'check-circle', tone: 'text-emerald-500' },
  error: { accent: 'bg-red-500', icon: 'alert', tone: 'text-red-500' },
  info: { accent: 'bg-brand-500', icon: 'info', tone: 'text-brand-500' }
}
</script>

<template>
  <div class="pointer-events-none fixed bottom-5 right-5 z-[60] flex w-[22rem] max-w-[calc(100vw-2.5rem)] flex-col gap-2.5" aria-live="polite">
    <transition-group
      enter-active-class="transition duration-300 ease-out"
      leave-active-class="transition duration-200 ease-in absolute"
      enter-from-class="opacity-0 translate-x-6"
      leave-to-class="opacity-0 translate-x-6"
    >
      <div
        v-for="toast in toasts"
        :key="toast.id"
        class="pointer-events-auto relative flex cursor-pointer items-start gap-3 overflow-hidden rounded-2xl border border-gray-200/80 bg-white p-3.5 pl-4 shadow-lg"
        @click="dismiss(toast.id)"
      >
        <span class="absolute inset-y-0 left-0 w-1" :class="styles[toast.kind].accent" />
        <Icon :name="styles[toast.kind].icon" class="mt-px h-5 w-5 shrink-0" :class="styles[toast.kind].tone" />
        <p class="flex-1 text-[13px] font-medium leading-relaxed text-gray-700">{{ toast.message }}</p>
        <Icon name="close" class="h-4 w-4 shrink-0 text-gray-400" />
      </div>
    </transition-group>
  </div>
</template>
