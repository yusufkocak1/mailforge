<script setup lang="ts">
import Icon from './Icon.vue'

withDefaults(defineProps<{ inverted?: boolean }>(), { inverted: false })
</script>

<template>
  <span class="flex items-center gap-2.5">
    <span
      v-if="inverted"
      class="flex h-10 w-10 items-center justify-center rounded-2xl"
      style="background: rgba(255, 255, 255, 0.14); backdrop-filter: blur(8px)"
    >
      <Icon name="mail" class="h-5 w-5 text-[#fff]" />
    </span>
    <span v-else class="logo-mark h-9 w-9 rounded-xl">
      <Icon name="mail" class="h-5 w-5" style="color: #fff" />
    </span>
    <span class="font-bold tracking-tight" :class="inverted ? 'text-lg text-[#fff]' : 'text-[17px] text-gray-900'">MailForge</span>
  </span>
</template>
