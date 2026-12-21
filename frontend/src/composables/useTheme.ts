import { ref, watch } from 'vue'
import { findAccent, themeVariables, type Accent, type Mode } from '@/theme/themes'

/**
 * Two independent choices, as in PostForge: light/dark/system mode and a color
 * accent. "System" follows the operating system preference live.
 */
export type ModePreference = Mode | 'system'

const MODE_KEY = 'mf_theme'
const ACCENT_KEY = 'mf_accent'

const media = typeof window !== 'undefined' && typeof window.matchMedia === 'function'
  ? window.matchMedia('(prefers-color-scheme: dark)')
  : null

function readMode(): ModePreference {
  const saved = localStorage.getItem(MODE_KEY)
  return saved === 'light' || saved === 'dark' || saved === 'system' ? saved : 'system'
}

const preference = ref<ModePreference>(readMode())
const accent = ref<Accent>(findAccent(localStorage.getItem(ACCENT_KEY)))
const mode = ref<Mode>(resolve(preference.value))

function resolve(value: ModePreference): Mode {
  if (value === 'system') return media?.matches ? 'dark' : 'light'
  return value
}

function apply() {
  const root = document.documentElement
  for (const [name, value] of Object.entries(themeVariables(accent.value, mode.value))) {
    root.style.setProperty(name, value)
  }
  root.classList.toggle('dark', mode.value === 'dark')
  root.style.colorScheme = mode.value
  root.dataset.accent = accent.value.id
}

watch(preference, (value) => {
  mode.value = resolve(value)
  localStorage.setItem(MODE_KEY, value)
})
watch([mode, accent], apply)
media?.addEventListener('change', () => {
  if (preference.value === 'system') mode.value = resolve('system')
})

const LABELS: Record<ModePreference, string> = { light: 'Açık tema', dark: 'Koyu tema', system: 'Sistem teması' }
const ICONS: Record<ModePreference, string> = { light: 'sun', dark: 'moon', system: 'device' }

export function useTheme() {
  return {
    accent,
    mode,
    preference,
    init: apply,
    selectAccent(id: string) {
      accent.value = findAccent(id)
      localStorage.setItem(ACCENT_KEY, accent.value.id)
    },
    setMode(value: ModePreference) {
      preference.value = value
    },
    cycle() {
      const order: ModePreference[] = ['light', 'dark', 'system']
      preference.value = order[(order.indexOf(preference.value) + 1) % order.length]
    },
    label: () => LABELS[preference.value],
    icon: () => ICONS[preference.value]
  }
}
