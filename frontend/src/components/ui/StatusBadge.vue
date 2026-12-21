<script setup lang="ts">
import { computed } from 'vue'

export type BadgeTone = 'success' | 'warning' | 'danger' | 'neutral' | 'info'

const props = withDefaults(defineProps<{ tone?: BadgeTone }>(), { tone: 'neutral' })

const style = computed(
  () =>
    ({
      success: { box: 'bg-emerald-50 text-emerald-800 ring-emerald-600/20', dot: 'bg-status-good' },
      warning: { box: 'bg-amber-50 text-amber-800 ring-amber-600/25', dot: 'bg-status-warning' },
      danger: { box: 'bg-red-50 text-red-800 ring-red-600/20', dot: 'bg-status-critical' },
      neutral: { box: 'bg-slate-100 text-slate-700 ring-slate-500/15', dot: 'bg-slate-400' },
      info: { box: 'bg-brand-50 text-brand-800 ring-brand-600/20', dot: 'bg-brand-600' }
    })[props.tone]
)
</script>

<template>
  <span
    class="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset"
    :class="style.box"
  >
    <span class="h-1.5 w-1.5 rounded-full" :class="style.dot" aria-hidden="true" />
    <slot />
  </span>
</template>
