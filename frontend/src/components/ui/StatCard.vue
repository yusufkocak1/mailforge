<script setup lang="ts">
import Icon from '../Icon.vue'

defineProps<{ label: string; value: string; hint?: string; icon?: string; tone?: 'good' | 'warning' | 'critical' | 'neutral' }>()
</script>

<template>
  <div class="card animate-fade-up">
    <div class="flex items-center justify-between">
      <span class="text-[13px] font-medium text-gray-500">{{ label }}</span>
      <span
        v-if="icon"
        class="flex h-8 w-8 items-center justify-center rounded-xl"
        :class="{
          'bg-emerald-500/10 text-emerald-600': tone === 'good',
          'bg-amber-500/10 text-amber-600': tone === 'warning',
          'bg-red-500/10 text-red-600': tone === 'critical',
          'bg-brand-500/10 text-brand-600': !tone || tone === 'neutral'
        }"
      >
        <Icon :name="icon" class="h-4 w-4" />
      </span>
    </div>
    <div class="mt-3 text-[28px] font-bold leading-none tracking-tight text-gray-900 tabular-nums">{{ value }}</div>
    <div v-if="hint" class="mt-2 text-xs text-gray-500">{{ hint }}</div>
    <slot />
  </div>
</template>
