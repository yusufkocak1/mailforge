<script setup lang="ts">
import { ref } from 'vue'
import Icon from '../Icon.vue'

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
    <span v-if="props.label" class="label">{{ props.label }}</span>
    <div class="copy-field">
      <div
        class="min-w-0 flex-1 px-3.5 py-2.5 text-sm text-gray-800"
        :class="[props.mono ? 'font-mono text-[13px]' : '', props.multiline ? 'break-all' : 'truncate']"
        :title="props.value"
      >
        {{ props.value }}
      </div>
      <button
        type="button"
        class="flex shrink-0 items-center gap-1.5 border-l border-gray-200 px-3 text-xs font-semibold transition hover:bg-white"
        :class="copied ? 'text-emerald-600' : 'text-gray-500 hover:text-brand-700'"
        :aria-label="`${props.label ?? 'Değeri'} kopyala`"
        @click="copy"
      >
        <Icon :name="copied ? 'check' : 'copy'" class="h-3.5 w-3.5" />
        {{ copied ? 'Kopyalandı' : 'Kopyala' }}
      </button>
    </div>
  </div>
</template>
