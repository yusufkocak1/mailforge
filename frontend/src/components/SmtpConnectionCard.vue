<script setup lang="ts">
import type { SmtpSettings } from '@/api/types'
import CopyField from '@/components/ui/CopyField.vue'

defineProps<{ smtp: SmtpSettings }>()
</script>

<template>
  <div class="space-y-3">
    <div class="grid gap-3 sm:grid-cols-2">
      <CopyField label="Sunucu (host)" :value="smtp.host" />
      <CopyField label="Kullanıcı adı" :value="smtp.username" />
      <CopyField label="Port" :value="`${smtp.port}`" />
      <CopyField label="Güvenlik" :value="smtp.security" />
    </div>
    <p class="text-xs leading-5 text-slate-500">
      SSL/TLS gerektiren uygulamalarda port {{ smtp.sslPort }} kullanın. PostForge’da <strong>Gönderici hesapları → MailForge</strong>
      hazır ayarını seçip kullanıcı adı ve şifreyi yapıştırmanız yeterli. Bounce bilgisi teslim webhook’u ile gelir; IMAP alanlarını boş bırakın.
    </p>
  </div>
</template>
