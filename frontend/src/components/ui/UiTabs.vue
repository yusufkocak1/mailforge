<script setup lang="ts">
defineProps<{ tabs: { key: string; label: string }[] }>()
const model = defineModel<string>({ required: true })
</script>

<template>
  <div class="mb-6 border-b border-slate-200" role="tablist">
    <nav class="-mb-px flex gap-6">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        role="tab"
        :aria-selected="model === tab.key"
        class="border-b-2 px-1 pb-3 text-sm font-medium transition-colors"
        :class="model === tab.key ? 'border-brand-700 text-brand-700' : 'border-transparent text-slate-500 hover:border-slate-300 hover:text-slate-700'"
        @click="model = tab.key"
      >
        {{ tab.label }}
      </button>
    </nav>
  </div>
</template>
