<script setup lang="ts">
import type { Domain } from '@/api/types'

const props = defineProps<{ domain: Domain; showMx: boolean }>()

const chips = () =>
  [
    { label: 'MX', ok: props.domain.mxOk, visible: props.showMx },
    { label: 'SPF', ok: props.domain.spfOk, visible: true },
    { label: 'DKIM', ok: props.domain.dkimOk, visible: true },
    { label: 'DMARC', ok: props.domain.dmarcOk, visible: true }
  ].filter((c) => c.visible)
</script>

<template>
  <div class="flex flex-wrap gap-1">
    <span
      v-for="chip in chips()"
      :key="chip.label"
      class="inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-[11px] font-semibold tracking-wide ring-1 ring-inset"
      :class="chip.ok ? 'bg-emerald-500/10 text-emerald-700 ring-emerald-500/20 dark:text-emerald-300' : 'bg-gray-500/10 text-gray-500 ring-gray-500/20'"
      :title="chip.ok ? `${chip.label} kaydı doğru` : `${chip.label} kaydı bulunamadı`"
    >
      <span aria-hidden="true">{{ chip.ok ? '✓' : '–' }}</span>{{ chip.label }}
    </span>
  </div>
</template>
