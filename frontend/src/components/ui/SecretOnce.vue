<script setup lang="ts">
import AppIcon from './AppIcon.vue'
import CopyField from './CopyField.vue'

defineProps<{ value: string; label?: string }>()
</script>

<template>
  <div class="rounded-lg bg-amber-50 p-4 ring-1 ring-inset ring-amber-200">
    <div class="mb-3 flex items-start gap-2 text-sm text-amber-900">
      <AppIcon name="alert" :size="18" class="mt-0.5 shrink-0" />
      <p>Bu şifre yalnız bir kez gösterilir. Şimdi kopyalayıp güvenli bir yerde saklayın; kaybederseniz yeni şifre üretmeniz gerekir.</p>
    </div>
    <CopyField :value="value" :label="label ?? 'Şifre'" />
  </div>
</template>
