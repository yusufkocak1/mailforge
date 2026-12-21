<script setup lang="ts">
withDefaults(defineProps<{ inverted?: boolean }>(), { inverted: false })
</script>

<template>
  <div class="flex items-center gap-2.5">
    <span class="flex h-8 w-8 items-center justify-center rounded-lg" :class="inverted ? 'bg-white/10 ring-1 ring-white/20' : 'bg-brand-700'">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="white" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true">
        <path d="M3.5 7.5l8.5 5.5 8.5-5.5" />
        <rect x="3.5" y="5.5" width="17" height="13" rx="2" />
      </svg>
    </span>
    <span class="text-[15px] font-semibold tracking-tight" :class="inverted ? 'text-white' : 'text-slate-900'">MailForge</span>
  </div>
</template>
