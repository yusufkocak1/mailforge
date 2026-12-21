<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { download } from '@/api/client'
import { deliveryApi, deliveryQueryString } from '@/api/endpoints'
import type { DeliveryPage, DeliveryRow, DeliveryStatus } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import { useToast } from '@/composables/useToast'
import { formatDateTime, formatNumber } from '@/utils/format'

const toast = useToast()
const PAGE_SIZE = 50

const filters = reactive({ status: '', q: '', range: '7d' })
const page = ref(0)
const result = ref<DeliveryPage | null>(null)
const loading = ref(false)
const selected = ref<DeliveryRow | null>(null)

const RANGES = [
  { key: '1d', label: 'Son 24 saat', hours: 24 },
  { key: '7d', label: 'Son 7 gün', hours: 24 * 7 },
  { key: '30d', label: 'Son 30 gün', hours: 24 * 30 },
  { key: '90d', label: 'Son 90 gün', hours: 24 * 90 }
]

const STATUS: Record<DeliveryStatus, { tone: 'success' | 'warning' | 'danger'; label: string }> = {
  SENT: { tone: 'success', label: 'Teslim edildi' },
  DEFERRED: { tone: 'warning', label: 'Ertelendi' },
  BOUNCED: { tone: 'danger', label: 'Geri döndü' },
  EXPIRED: { tone: 'danger', label: 'Süresi doldu' }
}

function query() {
  const hours = RANGES.find((r) => r.key === filters.range)?.hours ?? 24 * 7
  return {
    status: filters.status || undefined,
    q: filters.q.trim() || undefined,
    from: new Date(Date.now() - hours * 3600_000).toISOString()
  }
}

async function load() {
  loading.value = true
  try {
    result.value = await deliveryApi.list({ ...query(), page: page.value, size: PAGE_SIZE })
  } catch (e) {
    toast.error(e)
  } finally {
    loading.value = false
  }
}

async function exportCsv() {
  try {
    await download(`/deliveries/export${deliveryQueryString(query())}`, 'gonderim-kaydi.csv')
  } catch (e) {
    toast.error(e)
  }
}

let timer: ReturnType<typeof setTimeout> | undefined
watch(
  () => [filters.status, filters.range],
  () => {
    page.value = 0
    load()
  }
)
watch(
  () => filters.q,
  () => {
    clearTimeout(timer)
    timer = setTimeout(() => {
      page.value = 0
      load()
    }, 350)
  }
)
watch(page, load)
onMounted(load)
</script>

<template>
  <PageHeader title="Gönderim kaydı" description="Her alıcı için teslim sonucu. Ertelenen mesajlar Postfix tarafından 5 güne kadar yeniden denenir.">
    <template #actions>
      <UiButton variant="secondary" icon="download" @click="exportCsv">CSV indir</UiButton>
    </template>
  </PageHeader>

  <div class="mb-4 flex flex-wrap gap-3">
    <div class="relative min-w-[220px] flex-1">
      <AppIcon name="search" :size="16" class="pointer-events-none absolute left-3 top-2.5 text-slate-400" />
      <input v-model="filters.q" class="mf-input pl-9" placeholder="Alıcı, gönderen, kuyruk no ya da Message-ID" aria-label="Ara" />
    </div>
    <select v-model="filters.status" class="mf-input w-auto" aria-label="Durum">
      <option value="">Tüm durumlar</option>
      <option v-for="(value, key) in STATUS" :key="key" :value="key">{{ value.label }}</option>
    </select>
    <select v-model="filters.range" class="mf-input w-auto" aria-label="Zaman aralığı">
      <option v-for="range in RANGES" :key="range.key" :value="range.key">{{ range.label }}</option>
    </select>
  </div>

  <div class="mf-card overflow-hidden">
    <div class="overflow-x-auto">
      <table class="mf-table">
        <thead class="bg-slate-50/70">
          <tr>
            <th>Zaman</th>
            <th>Alıcı</th>
            <th>Gönderen</th>
            <th>Durum</th>
            <th>Ayrıntı</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-slate-100">
          <tr v-for="row in result?.items ?? []" :key="row.id" class="cursor-pointer" @click="selected = row">
            <td class="whitespace-nowrap text-slate-500">{{ formatDateTime(row.occurredAt) }}</td>
            <td class="font-medium text-slate-900">{{ row.recipient }}</td>
            <td>
              <div class="text-slate-700">{{ row.sender ?? '—' }}</div>
              <div class="mf-mono text-xs text-slate-400">{{ row.login }}</div>
            </td>
            <td><StatusBadge :tone="STATUS[row.status].tone">{{ STATUS[row.status].label }}</StatusBadge></td>
            <td class="max-w-xs truncate text-slate-500" :title="row.detail ?? ''">{{ row.dsn }} {{ row.detail }}</td>
          </tr>
        </tbody>
      </table>
      <div v-if="loading && !result" class="py-10 text-center text-sm text-slate-400">Yükleniyor…</div>
      <EmptyState v-else-if="result && result.items.length === 0" icon="list" title="Kayıt yok" description="Bu filtrelerle eşleşen teslim olayı bulunamadı." />
    </div>
    <div v-if="result && result.total > PAGE_SIZE" class="flex items-center justify-between border-t border-slate-100 px-4 py-3 text-sm text-slate-500">
      <span>{{ formatNumber(result.total) }} kayıttan {{ page * PAGE_SIZE + 1 }}–{{ Math.min((page + 1) * PAGE_SIZE, result.total) }}</span>
      <div class="flex gap-2">
        <UiButton size="sm" variant="secondary" :disabled="page === 0" @click="page--">Önceki</UiButton>
        <UiButton size="sm" variant="secondary" :disabled="(page + 1) * PAGE_SIZE >= result.total" @click="page++">Sonraki</UiButton>
      </div>
    </div>
  </div>

  <Teleport to="body">
    <div v-if="selected" class="fixed inset-0 z-40 bg-slate-900/30" @click="selected = null">
      <aside class="absolute inset-y-0 right-0 w-full max-w-md overflow-y-auto bg-white p-6 shadow-xl" @click.stop>
        <div class="mb-6 flex items-start justify-between">
          <div>
            <h2 class="text-base font-semibold text-slate-900">{{ selected.recipient }}</h2>
            <p class="mt-1 text-sm text-slate-500">{{ formatDateTime(selected.occurredAt) }}</p>
          </div>
          <button class="rounded-md p-1 text-slate-400 hover:bg-slate-100" aria-label="Kapat" @click="selected = null"><AppIcon name="x" /></button>
        </div>
        <StatusBadge :tone="STATUS[selected.status].tone">{{ STATUS[selected.status].label }}</StatusBadge>
        <dl class="mt-6 space-y-4 text-sm">
          <div v-for="[label, value] in [
            ['Gönderen', selected.sender],
            ['SMTP kullanıcısı', selected.login],
            ['Message-ID', selected.messageIdHeader],
            ['Kuyruk no', selected.queueId],
            ['DSN', selected.dsn],
            ['Karşı sunucu', selected.relay],
            ['Sunucu yanıtı', selected.detail]
          ]" :key="label as string">
            <dt class="text-xs font-medium text-slate-500">{{ label }}</dt>
            <dd class="mf-mono mt-1 break-all text-slate-800">{{ value ?? '—' }}</dd>
          </div>
        </dl>
      </aside>
    </div>
  </Teleport>
</template>
