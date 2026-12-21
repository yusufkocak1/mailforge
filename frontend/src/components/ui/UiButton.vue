<script setup lang="ts">
import { computed } from 'vue'
import Icon from '../Icon.vue'

const props = withDefaults(
  defineProps<{
    variant?: 'primary' | 'secondary' | 'soft' | 'danger' | 'ghost'
    size?: 'sm' | 'md'
    type?: 'button' | 'submit'
    loading?: boolean
    disabled?: boolean
    icon?: string
  }>(),
  { variant: 'primary', size: 'md', type: 'button', loading: false, disabled: false, icon: undefined }
)

const classes = computed(() => {
  const variant = {
    primary: 'btn-primary',
    secondary: 'btn-ghost',
    soft: 'btn-soft',
    danger: 'btn-danger',
    ghost: 'btn text-gray-600 hover:bg-gray-100 hover:text-gray-900'
  }[props.variant]
  return [variant, props.size === 'sm' ? 'btn-sm' : '']
})
</script>

<template>
  <button :type="props.type" :class="classes" :disabled="props.disabled || props.loading">
    <svg v-if="props.loading" class="h-4 w-4 animate-spin" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="12" cy="12" r="9" stroke="currentColor" stroke-opacity="0.25" stroke-width="3" />
      <path d="M21 12a9 9 0 00-9-9" stroke="currentColor" stroke-width="3" stroke-linecap="round" />
    </svg>
    <Icon v-else-if="props.icon" :name="props.icon" :class="props.size === 'sm' ? 'h-3.5 w-3.5' : 'h-4 w-4'" />
    <slot />
  </button>
</template>
