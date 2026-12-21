<script setup lang="ts">
defineProps<{ label: string; value: string; hint?: string; tone?: 'good' | 'warning' | 'critical' | 'neutral' }>()
</script>

<template>
  <div class="mf-card p-5">
    <div class="flex items-center gap-2 text-sm font-medium text-slate-500">
      <span
        v-if="tone && tone !== 'neutral'"
        class="h-2 w-2 rounded-full"
        :class="{ 'bg-status-good': tone === 'good', 'bg-status-warning': tone === 'warning', 'bg-status-critical': tone === 'critical' }"
        aria-hidden="true"
      />
      {{ label }}
    </div>
    <div class="mt-2 text-2xl font-semibold tracking-tight text-slate-900 tabular-nums">{{ value }}</div>
    <div v-if="hint" class="mt-1 text-xs text-slate-500">{{ hint }}</div>
    <slot />
  </div>
</template>
