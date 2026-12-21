<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { overviewApi } from '@/api/endpoints'
import type { Overview } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import CopyField from '@/components/ui/CopyField.vue'
import DeliveryChart from '@/components/DeliveryChart.vue'
import { useMeta } from '@/composables/useMeta'
import { useToast } from '@/composables/useToast'
import { formatNumber, percent } from '@/utils/format'

const overview = ref<Overview | null>(null)
const { meta, load: loadMeta } = useMeta()
const toast = useToast()

const WARNINGS: Record<string, { text: string; to: string }> = {
  UNVERIFIED_DOMAINS: { text: 'Doğrulanmamış alan adınız var; doğrulanana kadar bu alandan gönderim ve teslim alma kapalı.', to: '/domains' },
  SUSPENDED_CREDENTIALS: { text: 'Askıya alınmış SMTP kimliğiniz var.', to: '/smtp' },
  DAILY_LIMIT_NEAR: { text: 'Günlük gönderim limitinizin %90’ına ulaştınız.', to: '/deliveries' },
  HIGH_BOUNCE_RATE: { text: 'Bugün geri dönme oranı yüksek; alıcı listelerinizi kontrol edin.', to: '/deliveries' }
}

const quotaPercent = computed(() =>
  overview.value ? percent(overview.value.submittedToday, overview.value.dailySendLimit) : 0
)

onMounted(async () => {
  try {
    ;[overview.value] = await Promise.all([overviewApi.get(), loadMeta()])
  } catch (e) {
    toast.error(e)
  }
})
</script>

<template>
  <PageHeader title="Genel bakış" description="Bugünkü gönderim durumu, son 7 günün teslim özeti ve bağlantı bilgileri." />

  <div v-if="overview" class="space-y-6">
    <div v-if="overview.warnings.length" class="space-y-2">
      <RouterLink
        v-for="code in overview.warnings"
        :key="code"
        :to="WARNINGS[code]?.to ?? '/'"
        class="flex items-center gap-3 rounded-lg bg-amber-50 px-4 py-3 text-sm text-amber-900 ring-1 ring-inset ring-amber-200 hover:bg-amber-100/70"
      >
        <AppIcon name="alert" :size="18" class="shrink-0 text-amber-600" />
        <span class="flex-1">{{ WARNINGS[code]?.text ?? code }}</span>
        <AppIcon name="chevron" :size="16" class="text-amber-600" />
      </RouterLink>
    </div>

    <div v-if="overview.smtpEnabled" class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <StatCard label="Teslim edildi" tone="good" :value="formatNumber(overview.sentToday)" hint="Bugün" />
      <StatCard label="Ertelendi" tone="warning" :value="formatNumber(overview.deferredToday)" hint="Bugün, yeniden denenecek" />
      <StatCard label="Geri döndü" tone="critical" :value="formatNumber(overview.bouncedToday)" hint="Bugün" />
      <StatCard label="Günlük kota" :value="formatNumber(overview.submittedToday)" :hint="overview.dailySendLimit > 0 ? `${formatNumber(overview.dailySendLimit)} alıcıdan` : 'Sınırsız'">
        <div v-if="overview.dailySendLimit > 0" class="mt-3 h-1.5 overflow-hidden rounded-full bg-slate-100">
          <div
            class="h-full rounded-full"
            :class="quotaPercent >= 90 ? 'bg-status-critical' : quotaPercent >= 70 ? 'bg-status-warning' : 'bg-brand-600'"
            :style="{ width: `${quotaPercent}%` }"
          />
        </div>
      </StatCard>
    </div>

    <div class="grid gap-6 lg:grid-cols-3">
      <section v-if="overview.smtpEnabled" class="mf-card p-6 lg:col-span-2">
        <h2 class="mb-4 text-sm font-semibold text-slate-900">Son 7 gün</h2>
        <DeliveryChart :days="overview.lastSevenDays" />
      </section>

      <section class="mf-card divide-y divide-slate-100" :class="overview.smtpEnabled ? '' : 'lg:col-span-3'">
        <div class="p-6">
          <h2 class="text-sm font-semibold text-slate-900">Kaynaklar</h2>
          <dl class="mt-4 space-y-3 text-sm">
            <div class="flex justify-between"><dt class="text-slate-500">Alan adı</dt><dd class="font-medium tabular-nums">{{ overview.domains }}</dd></div>
            <div v-if="overview.inboxEnabled" class="flex justify-between"><dt class="text-slate-500">Posta kutusu</dt><dd class="font-medium tabular-nums">{{ overview.mailboxes }}</dd></div>
            <div v-if="overview.smtpEnabled" class="flex justify-between"><dt class="text-slate-500">Aktif SMTP kimliği</dt><dd class="font-medium tabular-nums">{{ overview.activeCredentials }}</dd></div>
          </dl>
        </div>
        <div v-if="meta" class="space-y-3 p-6">
          <h2 class="text-sm font-semibold text-slate-900">Bağlantı bilgileri</h2>
          <CopyField label="Sunucu" :value="meta.mailHostname" />
          <p class="text-xs leading-5 text-slate-500">
            <template v-if="overview.smtpEnabled || overview.inboxEnabled">Gönderim: {{ meta.submissionPort }} (STARTTLS)<template v-if="overview.smtpEnabled"> veya {{ meta.submissionsPort }} (SSL/TLS)</template>.</template>
            <template v-if="overview.inboxEnabled"> IMAP: {{ meta.imapsPort }} (SSL/TLS).</template>
          </p>
        </div>
      </section>
    </div>
  </div>
  <div v-else class="mf-card h-64 animate-pulse bg-slate-100/60" />
</template>
