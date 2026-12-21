<script setup lang="ts">
import { computed } from 'vue'

export type BadgeTone = 'success' | 'warning' | 'danger' | 'neutral' | 'info'

const props = withDefaults(defineProps<{ tone?: BadgeTone }>(), { tone: 'neutral' })

/** Same badge recipe as PostForge's StatusBadge: tinted fill, inset ring, status dot. */
const style = computed(
  () =>
    ({
      success: ['bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 ring-1 ring-inset ring-emerald-500/20', 'bg-status-good'],
      warning: ['bg-amber-500/10 text-amber-700 dark:text-amber-300 ring-1 ring-inset ring-amber-500/20', 'bg-status-warning'],
      danger: ['bg-red-500/10 text-red-600 dark:text-red-300 ring-1 ring-inset ring-red-500/20', 'bg-status-critical'],
      neutral: ['bg-gray-500/10 text-gray-600 ring-1 ring-inset ring-gray-500/20', 'bg-gray-400'],
      info: ['bg-brand-500/10 text-brand-700 ring-1 ring-inset ring-brand-500/20', 'bg-brand-500']
    })[props.tone]
)
</script>

<template>
  <span class="badge" :class="style[0]">
    <span class="h-1.5 w-1.5 rounded-full" :class="style[1]" aria-hidden="true" />
    <slot />
  </span>
</template>
