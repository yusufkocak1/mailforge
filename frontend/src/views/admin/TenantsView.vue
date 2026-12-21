<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { adminApi } from '@/api/endpoints'
import type { Tenant, TenantInput } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import DataTable from '@/components/ui/DataTable.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import { useMeta } from '@/composables/useMeta'
import { useWorkspace } from '@/composables/useWorkspace'
import { useToast } from '@/composables/useToast'
import { formatNumber, formatQuota } from '@/utils/format'

const router = useRouter()
const workspace = useWorkspace()
const toast = useToast()
const { meta, load: loadMeta } = useMeta()

const tenants = ref<Tenant[]>([])
const loading = ref(true)
const saving = ref(false)
const search = ref('')
const suspending = ref<Tenant | null>(null)
const suspendReason = ref('')

const emptyTenant = (): TenantInput => ({
  name: '', planCode: 'STANDARD', smtpEnabled: true, inboxEnabled: false, dailySendLimit: 5000,
  storageQuotaMb: 0, maxDomains: 0, maxMailboxes: 0, ownerEmail: ''
})
const form = reactive({ open: false, editing: null as Tenant | null, tenant: emptyTenant(), adminEmail: '', adminName: '', adminPassword: '' })

const filtered = computed(() => {
  const q = search.value.trim().toLowerCase()
  return q ? tenants.value.filter((t) => `${t.name} ${t.slug} ${t.ownerEmail ?? ''}`.toLowerCase().includes(q)) : tenants.value
})
const installed = (module: string) => meta.value?.modules.includes(module) ?? false

async function load() {
  loading.value = true
  try {
    tenants.value = await adminApi.tenants()
  } catch (e) {
    toast.error(e)
  } finally {
    loading.value = false
  }
}

function open(tenant: Tenant | null) {
  form.open = true
  form.editing = tenant
  form.tenant = tenant
    ? {
        name: tenant.name, planCode: tenant.planCode, smtpEnabled: tenant.smtpEnabled, inboxEnabled: tenant.inboxEnabled,
        dailySendLimit: tenant.dailySendLimit, storageQuotaMb: tenant.storageQuotaMb, maxDomains: tenant.maxDomains,
        maxMailboxes: tenant.maxMailboxes, ownerEmail: tenant.ownerEmail ?? ''
      }
    : { ...emptyTenant(), smtpEnabled: installed('smtp'), inboxEnabled: !installed('smtp') && installed('inbox') }
  form.adminEmail = ''
  form.adminName = ''
  form.adminPassword = ''
}

async function save() {
  saving.value = true
  const tenant = { ...form.tenant, ownerEmail: form.tenant.ownerEmail || null }
  try {
    if (form.editing) {
      await adminApi.updateTenant(form.editing.id, tenant)
    } else {
      await adminApi.createTenant({
        tenant,
        adminEmail: form.adminEmail || undefined,
        adminName: form.adminName || undefined,
        adminPassword: form.adminPassword || undefined
      })
    }
    toast.success('Kuruluş kaydedildi.')
    form.open = false
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function toggleSuspend() {
  if (!suspending.value) return
  saving.value = true
  try {
    if (suspending.value.status === 'ACTIVE') await adminApi.suspendTenant(suspending.value.id, suspendReason.value)
    else await adminApi.activateTenant(suspending.value.id)
    suspending.value = null
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

function manage(tenant: Tenant) {
  workspace.select(tenant.id)
  router.push({ name: 'overview' })
}

onMounted(() => {
  load()
  loadMeta().catch(() => undefined)
})
</script>

<template>
  <PageHeader title="Kuruluşlar" description="Müşteriler, açık modülleri ve limitleri. Bir kuruluşu yönetmek için seçin.">
    <template #actions>
      <UiButton icon="plus" @click="open(null)">Kuruluş oluştur</UiButton>
    </template>
  </PageHeader>

  <div class="relative mb-4 max-w-sm">
    <AppIcon name="search" :size="16" class="pointer-events-none absolute left-3 top-2.5 text-slate-400" />
    <input v-model="search" class="mf-input pl-9" placeholder="Ad, kısa ad ya da e-posta" aria-label="Kuruluş ara" />
  </div>

  <div class="mf-card overflow-hidden">
    <DataTable
      :columns="[{ key: 'name', label: 'Kuruluş' }, { key: 'modules', label: 'Modüller' }, { key: 'limits', label: 'Limitler' }, { key: 'status', label: 'Durum' }, { key: 'actions', label: '', align: 'right' }]"
      :rows="filtered"
      :loading="loading"
    >
      <template #cell-name="{ row }">
        <p class="font-medium text-slate-900">{{ row.name }}</p>
        <p class="text-xs text-slate-500">{{ row.ownerEmail ?? row.slug }}<template v-if="row.externalSource"> · {{ row.externalSource }} #{{ row.externalOrgId }}</template></p>
      </template>
      <template #cell-modules="{ row }">
        <div class="flex gap-1">
          <StatusBadge v-if="row.smtpEnabled" tone="info">SMTP</StatusBadge>
          <StatusBadge v-if="row.inboxEnabled" tone="info">Gelen kutusu</StatusBadge>
        </div>
      </template>
      <template #cell-limits="{ row }">
        <p class="text-xs text-slate-600">Günlük {{ row.dailySendLimit > 0 ? formatNumber(row.dailySendLimit) : 'sınırsız' }} · Depolama {{ row.storageQuotaMb > 0 ? formatQuota(row.storageQuotaMb) : 'sınırsız' }}</p>
      </template>
      <template #cell-status="{ row }">
        <StatusBadge :tone="row.status === 'ACTIVE' ? 'success' : 'danger'">{{ row.status === 'ACTIVE' ? 'Aktif' : 'Askıda' }}</StatusBadge>
      </template>
      <template #cell-actions="{ row }">
        <div class="flex justify-end gap-1">
          <UiButton size="sm" @click="manage(row)">Yönet</UiButton>
          <UiButton size="sm" variant="ghost" @click="open(row)">Düzenle</UiButton>
          <UiButton size="sm" variant="ghost" @click="suspending = row; suspendReason = ''">{{ row.status === 'ACTIVE' ? 'Askıya al' : 'Etkinleştir' }}</UiButton>
        </div>
      </template>
      <template #empty>
        <EmptyState icon="building" title="Kuruluş yok" description="İlk müşterinizi oluşturun ya da PostForge entegrasyonunun açmasını bekleyin." />
      </template>
    </DataTable>
  </div>

  <UiModal v-if="form.open" :title="form.editing ? form.editing.name : 'Kuruluş oluştur'" width="lg" @close="form.open = false">
    <form id="tenant-form" class="space-y-5" @submit.prevent="save">
      <div class="grid gap-4 sm:grid-cols-2">
        <div><label class="mf-label" for="t-name">Ad</label><input id="t-name" v-model="form.tenant.name" class="mf-input" required /></div>
        <div><label class="mf-label" for="t-owner">Sahip e-postası</label><input id="t-owner" v-model="form.tenant.ownerEmail" type="email" class="mf-input" /></div>
      </div>
      <fieldset>
        <legend class="mf-label">Modüller</legend>
        <div class="grid gap-2 sm:grid-cols-2">
          <label class="flex items-start gap-3 rounded-lg p-3 ring-1 ring-inset ring-slate-200" :class="!installed('smtp') ? 'opacity-50' : ''">
            <input v-model="form.tenant.smtpEnabled" type="checkbox" :disabled="!installed('smtp')" class="mt-0.5 rounded border-slate-300 text-brand-700 focus:ring-brand-600" />
            <span><span class="block text-sm font-medium text-slate-900">SMTP gönderimi</span><span class="text-xs text-slate-500">Uygulama kimlikleri, limitler, gönderim kaydı{{ installed('smtp') ? '' : ' (sunucuda kurulu değil)' }}</span></span>
          </label>
          <label class="flex items-start gap-3 rounded-lg p-3 ring-1 ring-inset ring-slate-200" :class="!installed('inbox') ? 'opacity-50' : ''">
            <input v-model="form.tenant.inboxEnabled" type="checkbox" :disabled="!installed('inbox')" class="mt-0.5 rounded border-slate-300 text-brand-700 focus:ring-brand-600" />
            <span><span class="block text-sm font-medium text-slate-900">Gelen kutusu</span><span class="text-xs text-slate-500">Posta kutuları, takma adlar, IMAP{{ installed('inbox') ? '' : ' (sunucuda kurulu değil)' }}</span></span>
          </label>
        </div>
      </fieldset>
      <div class="grid gap-4 sm:grid-cols-4">
        <div><label class="mf-label" for="t-daily">Günlük gönderim</label><input id="t-daily" v-model.number="form.tenant.dailySendLimit" type="number" min="0" class="mf-input" /></div>
        <div><label class="mf-label" for="t-storage">Depolama (MB)</label><input id="t-storage" v-model.number="form.tenant.storageQuotaMb" type="number" min="0" class="mf-input" /></div>
        <div><label class="mf-label" for="t-domains">Alan adı</label><input id="t-domains" v-model.number="form.tenant.maxDomains" type="number" min="0" class="mf-input" /></div>
        <div><label class="mf-label" for="t-boxes">Posta kutusu</label><input id="t-boxes" v-model.number="form.tenant.maxMailboxes" type="number" min="0" class="mf-input" /></div>
        <p class="mf-hint -mt-2 sm:col-span-4">0 sınırsız demektir.</p>
      </div>
      <div v-if="!form.editing" class="rounded-lg bg-slate-50 p-4 ring-1 ring-inset ring-slate-200">
        <p class="mb-3 text-sm font-medium text-slate-900">İlk yönetici (isteğe bağlı)</p>
        <div class="grid gap-4 sm:grid-cols-3">
          <input v-model="form.adminName" class="mf-input" placeholder="Ad soyad" aria-label="Yönetici adı" />
          <input v-model="form.adminEmail" type="email" class="mf-input" placeholder="E-posta" aria-label="Yönetici e-postası" />
          <input v-model="form.adminPassword" type="password" minlength="10" autocomplete="new-password" class="mf-input" placeholder="Geçici şifre" aria-label="Yönetici şifresi" />
        </div>
      </div>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="form.open = false">Vazgeç</UiButton>
      <UiButton type="submit" form="tenant-form" :loading="saving">Kaydet</UiButton>
    </template>
  </UiModal>

  <UiModal v-if="suspending" :title="suspending.status === 'ACTIVE' ? `${suspending.name} askıya alınsın mı?` : `${suspending.name} etkinleştirilsin mi?`" @close="suspending = null">
    <p class="text-sm text-slate-600">
      {{ suspending.status === 'ACTIVE' ? 'Kuruluşun tüm gönderimi, gelen postası ve panel girişi durur.' : 'Kuruluş yeniden gönderebilir ve posta alabilir.' }}
    </p>
    <div v-if="suspending.status === 'ACTIVE'" class="mt-4">
      <label class="mf-label" for="reason">Neden</label>
      <input id="reason" v-model="suspendReason" class="mf-input" placeholder="Ödeme gecikti, kötüye kullanım…" />
    </div>
    <template #footer>
      <UiButton variant="secondary" @click="suspending = null">Vazgeç</UiButton>
      <UiButton :variant="suspending.status === 'ACTIVE' ? 'danger' : 'primary'" :loading="saving" @click="toggleSuspend">
        {{ suspending.status === 'ACTIVE' ? 'Askıya al' : 'Etkinleştir' }}
      </UiButton>
    </template>
  </UiModal>
</template>
