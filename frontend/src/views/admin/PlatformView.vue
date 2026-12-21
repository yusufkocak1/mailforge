<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { adminApi, auditApi } from '@/api/endpoints'
import type { AuditPage, PlatformHealth, SuspendedCredential } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import StatCard from '@/components/ui/StatCard.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import UiButton from '@/components/ui/UiButton.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import { useToast } from '@/composables/useToast'
import { formatDateTime, formatNumber } from '@/utils/format'

const toast = useToast()
const health = ref<PlatformHealth | null>(null)
const suspended = ref<SuspendedCredential[]>([])
const audit = ref<AuditPage | null>(null)

function maillogFresh(value: string | null) {
  return value !== null && Date.now() - new Date(value).getTime() < 15 * 60_000
}

async function load() {
  try {
    ;[health.value, suspended.value, audit.value] = await Promise.all([adminApi.health(), adminApi.suspendedCredentials(), auditApi.platform(0)])
  } catch (e) {
    toast.error(e)
  }
}

onMounted(load)
</script>

<template>
  <PageHeader title="Sunucu durumu" description="Motor bağlantıları, son bir saatin trafiği ve kötüye kullanım nedeniyle durdurulan kimlikler.">
    <template #actions>
      <UiButton variant="secondary" icon="refresh" @click="load">Yenile</UiButton>
    </template>
  </PageHeader>

  <div v-if="health" class="space-y-6">
    <section class="mf-card flex flex-wrap items-center gap-x-8 gap-y-3 p-5 text-sm">
      <span class="font-medium text-slate-900">{{ health.mailHostname }}</span>
      <span class="flex items-center gap-2 text-slate-600">Veritabanı <StatusBadge :tone="health.database ? 'success' : 'danger'">{{ health.database ? 'Bağlı' : 'Yok' }}</StatusBadge></span>
      <span class="flex items-center gap-2 text-slate-600">Redis (DKIM) <StatusBadge :tone="health.redis ? 'success' : 'danger'">{{ health.redis ? 'Bağlı' : 'Yok' }}</StatusBadge></span>
      <span class="flex items-center gap-2 text-slate-600">
        Teslim günlüğü
        <StatusBadge :tone="maillogFresh(health.maillogUpdatedAt) ? 'success' : 'warning'">{{ formatDateTime(health.maillogUpdatedAt) }}</StatusBadge>
      </span>
      <span class="flex items-center gap-2 text-slate-600">
        Modüller
        <StatusBadge v-for="module in health.modules" :key="module" tone="info">{{ module === 'smtp' ? 'SMTP' : 'Gelen kutusu' }}</StatusBadge>
      </span>
    </section>

    <div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <StatCard label="Gönderilen (1 saat)" :value="formatNumber(health.submittedLastHour)" />
      <StatCard label="Ertelenen (1 saat)" tone="warning" :value="formatNumber(health.deferredLastHour)" />
      <StatCard label="Geri dönen (1 saat)" tone="critical" :value="formatNumber(health.bouncedLastHour)" />
      <StatCard label="Bekleyen webhook" :value="formatNumber(health.pendingWebhooks)" :hint="`${health.activeTenants} / ${health.tenants} kuruluş aktif`" />
    </div>

    <section class="mf-card overflow-hidden">
      <h2 class="border-b border-slate-100 px-5 py-4 text-sm font-semibold text-slate-900">Askıdaki SMTP kimlikleri</h2>
      <table v-if="suspended.length" class="mf-table">
        <thead class="bg-slate-50/70"><tr><th>Kuruluş</th><th>Kimlik</th><th>Neden</th><th>Son kullanım</th></tr></thead>
        <tbody class="divide-y divide-slate-100">
          <tr v-for="item in suspended" :key="item.id">
            <td>{{ item.tenantName }}</td>
            <td><p class="font-medium text-slate-900">{{ item.name }}</p><p class="mf-mono text-xs text-slate-500">{{ item.username }}</p></td>
            <td class="text-red-700">{{ item.reason }}</td>
            <td class="text-slate-500">{{ formatDateTime(item.lastUsedAt) }}</td>
          </tr>
        </tbody>
      </table>
      <EmptyState v-else icon="shield" title="Askıda kimlik yok" description="Yüksek geri dönme ya da ani sıçrama görülen kimlikler burada listelenir." />
    </section>

    <section v-if="audit" class="mf-card overflow-hidden">
      <h2 class="border-b border-slate-100 px-5 py-4 text-sm font-semibold text-slate-900">Son yönetim işlemleri</h2>
      <table class="mf-table">
        <tbody class="divide-y divide-slate-100">
          <tr v-for="entry in audit.items.slice(0, 15)" :key="entry.id">
            <td class="whitespace-nowrap text-slate-500">{{ formatDateTime(entry.createdAt) }}</td>
            <td>{{ entry.actor }}</td>
            <td class="mf-mono">{{ entry.action }}</td>
            <td class="max-w-xs truncate text-slate-500">{{ entry.detail ?? '' }}</td>
          </tr>
        </tbody>
      </table>
    </section>
  </div>
</template>
