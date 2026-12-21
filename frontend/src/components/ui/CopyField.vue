<script setup lang="ts">
import { ref } from 'vue'
import AppIcon from './AppIcon.vue'

const props = withDefaults(defineProps<{ value: string; label?: string; mono?: boolean; multiline?: boolean }>(), {
  label: undefined,
  mono: true,
  multiline: false
})
const copied = ref(false)

async function copy() {
  try {
    await navigator.clipboard.writeText(props.value)
  } catch {
    const area = document.createElement('textarea')
    area.value = props.value
    document.body.appendChild(area)
    area.select()
    document.execCommand('copy')
    area.remove()
  }
  copied.value = true
  setTimeout(() => (copied.value = false), 1500)
}
</script>

<template>
  <div>
    <span v-if="props.label" class="mb-1 block text-xs font-medium text-slate-500">{{ props.label }}</span>
    <div class="flex items-stretch overflow-hidden rounded-lg bg-slate-50 ring-1 ring-inset ring-slate-200">
      <div
        class="min-w-0 flex-1 px-3 py-2 text-sm text-slate-800"
        :class="[props.mono ? 'mf-mono' : '', props.multiline ? 'break-all' : 'truncate']"
        :title="props.value"
      >
        {{ props.value }}
      </div>
      <button
        type="button"
        class="flex shrink-0 items-center gap-1 border-l border-slate-200 px-3 text-xs font-medium text-slate-600 hover:bg-white hover:text-brand-700"
        :aria-label="`${props.label ?? 'Değeri'} kopyala`"
        @click="copy"
      >
        <AppIcon :name="copied ? 'check' : 'copy'" :size="14" />
        {{ copied ? 'Kopyalandı' : 'Kopyala' }}
      </button>
    </div>
  </div>
</template>
