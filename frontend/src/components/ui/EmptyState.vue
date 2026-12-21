<script setup lang="ts">
import AppIcon from './AppIcon.vue'

defineProps<{ icon: string; title: string; description?: string }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-6 py-14 text-center">
    <div class="mb-3 flex h-11 w-11 items-center justify-center rounded-full bg-brand-50 text-brand-700">
      <AppIcon :name="icon" :size="22" />
    </div>
    <h3 class="text-sm font-semibold text-slate-900">{{ title }}</h3>
    <p v-if="description" class="mt-1 max-w-sm text-sm text-slate-500">{{ description }}</p>
    <div v-if="$slots.default" class="mt-4"><slot /></div>
  </div>
</template>
