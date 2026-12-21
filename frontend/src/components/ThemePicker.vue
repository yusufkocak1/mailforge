<script setup lang="ts">
import { ACCENTS } from '@/theme/themes'
import { useTheme, type ModePreference } from '@/composables/useTheme'
import Icon from './Icon.vue'

withDefaults(defineProps<{ compact?: boolean }>(), { compact: false })
const theme = useTheme()

const modes: { key: ModePreference; label: string; icon: string }[] = [
  { key: 'light', label: 'Açık', icon: 'sun' },
  { key: 'dark', label: 'Koyu', icon: 'moon' },
  { key: 'system', label: 'Sistem', icon: 'device' }
]
</script>

<template>
  <div class="space-y-4">
    <div>
      <p class="label">Renk teması</p>
      <div class="grid gap-2" :class="compact ? 'grid-cols-1' : 'sm:grid-cols-2 lg:grid-cols-3'" role="radiogroup" aria-label="Renk teması">
        <button
          v-for="accent in ACCENTS"
          :key="accent.id"
          type="button"
          role="radio"
          :aria-checked="theme.accent.value.id === accent.id"
          class="flex items-center gap-3 rounded-xl border p-2.5 text-left transition"
          :class="theme.accent.value.id === accent.id ? 'border-brand-500 bg-brand-50' : 'border-gray-200 hover:border-gray-300 hover:bg-gray-50'"
          @click="theme.selectAccent(accent.id)"
        >
          <span
            class="h-9 w-9 shrink-0 rounded-xl shadow-xs"
            :style="{ backgroundImage: `linear-gradient(135deg, ${accent.gradient[0]}, ${accent.gradient[2]})` }"
            aria-hidden="true"
          />
          <span class="min-w-0 flex-1">
            <span class="flex items-center gap-1.5 section-title">
              {{ accent.label }}
              <span class="nav-badge-muted">{{ accent.warm ? 'sıcak' : 'serin' }}</span>
            </span>
            <span v-if="!compact" class="block truncate text-xs text-gray-500">{{ accent.description }}</span>
          </span>
          <Icon v-if="theme.accent.value.id === accent.id" name="check-circle" class="h-[18px] w-[18px] text-brand-600" />
        </button>
      </div>
    </div>
    <div>
      <p class="label">Görünüm</p>
      <div class="inline-flex rounded-xl border border-gray-200 bg-gray-50 p-1" role="radiogroup" aria-label="Görünüm">
        <button
          v-for="mode in modes"
          :key="mode.key"
          type="button"
          role="radio"
          :aria-checked="theme.preference.value === mode.key"
          class="flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-[13px] font-medium transition"
          :class="theme.preference.value === mode.key ? 'bg-white text-gray-900 shadow-xs' : 'text-gray-500 hover:text-gray-800'"
          @click="theme.setMode(mode.key)"
        >
          <Icon :name="mode.icon" class="h-4 w-4" />
          {{ mode.label }}
        </button>
      </div>
    </div>
  </div>
</template>
