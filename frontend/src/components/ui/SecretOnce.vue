<script setup lang="ts">
import Icon from '../Icon.vue'
import CopyField from './CopyField.vue'

defineProps<{ value: string; label?: string }>()
</script>

<template>
  <div class="alert-warn flex-col">
    <div class="flex items-start gap-2">
      <Icon name="alert" class="mt-0.5 h-[18px] w-[18px] shrink-0" />
      <p>Bu şifre yalnız bir kez gösterilir. Şimdi kopyalayıp güvenli bir yerde saklayın; kaybederseniz yeni şifre üretmeniz gerekir.</p>
    </div>
    <CopyField :value="value" :label="label ?? 'Şifre'" />
  </div>
</template>
