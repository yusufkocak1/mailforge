<script setup lang="ts">
defineProps<{ tabs: { key: string; label: string }[] }>()
const model = defineModel<string>({ required: true })
</script>

<template>
  <div class="mb-6 border-b border-gray-200" role="tablist">
    <nav class="flex gap-6">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        role="tab"
        :aria-selected="model === tab.key"
        class="tab"
        :class="model === tab.key && 'tab-active'"
        @click="model = tab.key"
      >
        {{ tab.label }}
      </button>
    </nav>
  </div>
</template>
