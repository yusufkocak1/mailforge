<script setup lang="ts">
import Icon from '../Icon.vue'

defineProps<{ icon: string; title: string; description?: string }>()
</script>

<template>
  <div class="empty-state m-4">
    <span class="flex h-12 w-12 items-center justify-center rounded-2xl bg-brand-50 text-brand-600">
      <Icon :name="icon" class="h-6 w-6" />
    </span>
    <h3 class="section-title">{{ title }}</h3>
    <p v-if="description" class="max-w-sm text-sm text-gray-500">{{ description }}</p>
    <div v-if="$slots.default" class="mt-1"><slot /></div>
  </div>
</template>
