<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { aliasApi, domainApi, mailboxApi } from '@/api/endpoints'
import type { Alias, Domain, Mailbox } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import DataTable from '@/components/ui/DataTable.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import CopyField from '@/components/ui/CopyField.vue'
import { useAuth } from '@/composables/useAuth'
import { useMeta } from '@/composables/useMeta'
import { useToast } from '@/composables/useToast'
import { formatQuota } from '@/utils/format'

const auth = useAuth()
const toast = useToast()
const { meta, load: loadMeta } = useMeta()

const tab = ref('mailboxes')
const mailboxes = ref<Mailbox[]>([])
const aliases = ref<Alias[]>([])
const domains = ref<Domain[]>([])
const loading = ref(true)
const saving = ref(false)

const mailboxForm = reactive({ open: false, editing: null as Mailbox | null, localPart: '', domainId: 0, displayName: '', password: '', quotaMb: 1024, active: true })
const passwordForm = reactive({ target: null as Mailbox | null, password: '' })
const aliasForm = reactive({ open: false, editing: null as Alias | null, localPart: '', domainId: 0, destinations: '', active: true })
const removing = ref<{ kind: 'mailbox' | 'alias'; id: number; label: string } | null>(null)

const unverified = computed(() => domains.value.filter((d) => !d.verified))

async function load() {
  loading.value = true
  try {
    ;[mailboxes.value, aliases.value, domains.value] = await Promise.all([mailboxApi.list(), aliasApi.list(), domainApi.list()])
  } catch (e) {
    toast.error(e)
  } finally {
    loading.value = false
  }
}

function openMailbox(mailbox: Mailbox | null) {
  Object.assign(mailboxForm, {
    open: true,
    editing: mailbox,
    localPart: '',
    domainId: domains.value[0]?.id ?? 0,
    displayName: mailbox?.displayName ?? '',
    password: '',
    quotaMb: mailbox?.quotaMb ?? 1024,
    active: mailbox?.active ?? true
  })
}

async function saveMailbox() {
  saving.value = true
  try {
    if (mailboxForm.editing) {
      await mailboxApi.update(mailboxForm.editing.id, { displayName: mailboxForm.displayName || null, quotaMb: mailboxForm.quotaMb, active: mailboxForm.active })
      toast.success('Posta kutusu güncellendi.')
    } else {
      await mailboxApi.create({ localPart: mailboxForm.localPart, domainId: mailboxForm.domainId, displayName: mailboxForm.displayName || null, password: mailboxForm.password, quotaMb: mailboxForm.quotaMb })
      toast.success('Posta kutusu açıldı.')
    }
    mailboxForm.open = false
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function savePassword() {
  if (!passwordForm.target) return
  saving.value = true
  try {
    await mailboxApi.setPassword(passwordForm.target.id, passwordForm.password)
    toast.success('Şifre değiştirildi.')
    passwordForm.target = null
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

function openAlias(alias: Alias | null) {
  Object.assign(aliasForm, {
    open: true,
    editing: alias,
    localPart: alias ? alias.source.split('@')[0] : '',
    domainId: alias?.domainId ?? domains.value[0]?.id ?? 0,
    destinations: alias ? alias.destinations.join('\n') : '',
    active: alias?.active ?? true
  })
}

async function saveAlias() {
  saving.value = true
  const input = {
    localPart: aliasForm.localPart,
    domainId: aliasForm.domainId,
    destinations: aliasForm.destinations.split(/[\s,;]+/).filter(Boolean),
    active: aliasForm.active
  }
  try {
    if (aliasForm.editing) await aliasApi.update(aliasForm.editing.id, input)
    else await aliasApi.create(input)
    toast.success('Takma ad kaydedildi.')
    aliasForm.open = false
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function confirmRemove() {
  if (!removing.value) return
  saving.value = true
  try {
    if (removing.value.kind === 'mailbox') await mailboxApi.remove(removing.value.id)
    else await aliasApi.remove(removing.value.id)
    toast.success('Silindi.')
    removing.value = null
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  load()
  loadMeta().catch(() => undefined)
})
</script>

<template>
  <PageHeader title="Posta kutuları" description="Kurumsal adresler, yönlendirmeler ve kota. Kullanıcılar IMAP ile her istemciden bağlanır.">
    <template #actions>
      <UiButton v-if="auth.isAdmin.value && tab === 'mailboxes'" icon="plus" :disabled="!domains.length" @click="openMailbox(null)">Posta kutusu aç</UiButton>
      <UiButton v-if="auth.isAdmin.value && tab === 'aliases'" icon="plus" :disabled="!domains.length" @click="openAlias(null)">Takma ad ekle</UiButton>
    </template>
  </PageHeader>

  <p v-if="unverified.length" class="mb-6 alert-warn">
    {{ unverified.map((d) => d.name).join(', ') }} henüz doğrulanmadı; bu alanlardaki kutular doğrulamadan sonra posta almaya başlar.
  </p>

  <UiTabs v-model="tab" :tabs="[{ key: 'mailboxes', label: `Posta kutuları (${mailboxes.length})` }, { key: 'aliases', label: `Takma adlar (${aliases.length})` }, { key: 'connect', label: 'Bağlantı' }]" />

  <div v-if="tab === 'mailboxes'">
    <DataTable
      :columns="[{ key: 'address', label: 'Adres' }, { key: 'displayName', label: 'Görünen ad' }, { key: 'quotaMb', label: 'Kota' }, { key: 'active', label: 'Durum' }, { key: 'actions', label: '', align: 'right' }]"
      :rows="mailboxes"
      :loading="loading"
    >
      <template #cell-address="{ row }"><span class="font-medium text-gray-900">{{ row.address }}</span></template>
      <template #cell-displayName="{ row }">{{ row.displayName ?? '—' }}</template>
      <template #cell-quotaMb="{ row }">{{ formatQuota(row.quotaMb) }}</template>
      <template #cell-active="{ row }"><StatusBadge :tone="row.active ? 'success' : 'neutral'">{{ row.active ? 'Aktif' : 'Kapalı' }}</StatusBadge></template>
      <template #cell-actions="{ row }">
        <div v-if="auth.isAdmin.value" class="flex justify-end gap-1">
          <UiButton size="sm" variant="ghost" @click="openMailbox(row)">Düzenle</UiButton>
          <UiButton size="sm" variant="ghost" @click="passwordForm.target = row; passwordForm.password = ''">Şifre</UiButton>
          <a
            class="btn btn-sm text-gray-600 hover:bg-gray-100 hover:text-gray-900"
            :href="`/api/public/autoconfig/apple?email=${encodeURIComponent(row.address)}`"
            :title="`${row.address} için iPhone/iPad/Mac Mail profili: dosyayı cihazda açın, şifre kurulumda sorulur`"
          >iPhone profili</a>
          <UiButton size="sm" variant="ghost" icon="trash" :aria-label="`${row.address} sil`" @click="removing = { kind: 'mailbox', id: row.id, label: row.address }" />
        </div>
      </template>
      <template #empty>
        <EmptyState icon="inbox" title="Henüz posta kutusu yok" :description="domains.length ? 'İlk kurumsal adresinizi açın.' : 'Önce bir alan adı ekleyin.'" />
      </template>
    </DataTable>
  </div>

  <div v-else-if="tab === 'aliases'">
    <DataTable
      :columns="[{ key: 'source', label: 'Adres' }, { key: 'destinations', label: 'Yönlendirilen' }, { key: 'active', label: 'Durum' }, { key: 'actions', label: '', align: 'right' }]"
      :rows="aliases"
      :loading="loading"
    >
      <template #cell-source="{ row }"><span class="font-medium text-gray-900">{{ row.source }}</span></template>
      <template #cell-destinations="{ row }"><span class="text-gray-600">{{ row.destinations.join(', ') }}</span></template>
      <template #cell-active="{ row }"><StatusBadge :tone="row.active ? 'success' : 'neutral'">{{ row.active ? 'Aktif' : 'Kapalı' }}</StatusBadge></template>
      <template #cell-actions="{ row }">
        <div v-if="auth.isAdmin.value" class="flex justify-end gap-1">
          <UiButton size="sm" variant="ghost" @click="openAlias(row)">Düzenle</UiButton>
          <UiButton size="sm" variant="ghost" icon="trash" :aria-label="`${row.source} sil`" @click="removing = { kind: 'alias', id: row.id, label: row.source }" />
        </div>
      </template>
      <template #empty>
        <EmptyState icon="mail" title="Takma ad yok" description="Örneğin satis@ adresini birden çok kişiye yönlendirin." />
      </template>
    </DataTable>
  </div>

  <div v-else-if="meta" class="card grid gap-6 p-6 md:grid-cols-2">
    <div class="space-y-3">
      <h2 class="section-title">Gelen posta (IMAP)</h2>
      <CopyField label="Sunucu" :value="meta.mailHostname" />
      <CopyField label="Port ve güvenlik" :value="`${meta.imapsPort} · SSL/TLS`" :mono="false" />
    </div>
    <div class="space-y-3">
      <h2 class="section-title">Giden posta (SMTP)</h2>
      <CopyField label="Sunucu" :value="meta.mailHostname" />
      <CopyField label="Port ve güvenlik" :value="`${meta.submissionPort} · STARTTLS`" :mono="false" />
    </div>
    <p class="text-sm text-gray-500 md:col-span-2">Kullanıcı adı tam e-posta adresidir, şifre posta kutusu şifresidir. Thunderbird, Outlook, iOS ve Android Mail bu ayarlarla çalışır.</p>
  </div>

  <UiModal v-if="mailboxForm.open" :title="mailboxForm.editing ? mailboxForm.editing.address : 'Posta kutusu aç'" @close="mailboxForm.open = false">
    <form id="mailbox-form" class="space-y-4" @submit.prevent="saveMailbox">
      <div v-if="!mailboxForm.editing">
        <label class="label">Adres</label>
        <div class="flex rounded-xl border border-gray-200 bg-white shadow-xs transition focus-within:border-brand-500 focus-within:ring-4 focus-within:ring-brand-500/10">
          <input v-model="mailboxForm.localPart" class="min-w-0 flex-1 rounded-l-xl border-0 bg-transparent px-3.5 py-2.5 text-sm text-gray-900 placeholder:text-gray-400 focus:outline-none focus:ring-0" placeholder="ad.soyad" required />
          <select v-model.number="mailboxForm.domainId" class="rounded-r-xl border-0 border-l border-gray-200 bg-gray-50 py-2.5 pl-3 pr-8 text-sm text-gray-600 focus:outline-none focus:ring-0">
            <option v-for="d in domains" :key="d.id" :value="d.id">@{{ d.name }}</option>
          </select>
        </div>
      </div>
      <div>
        <label class="label" for="mb-name">Görünen ad</label>
        <input id="mb-name" v-model="mailboxForm.displayName" class="input" />
      </div>
      <div v-if="!mailboxForm.editing">
        <label class="label" for="mb-pass">Şifre</label>
        <input id="mb-pass" v-model="mailboxForm.password" type="password" minlength="10" autocomplete="new-password" class="input" required />
        <p class="hint">En az 10 karakter.</p>
      </div>
      <div>
        <label class="label" for="mb-quota">Kota (MB)</label>
        <input id="mb-quota" v-model.number="mailboxForm.quotaMb" type="number" min="0" class="input" />
        <p class="hint">0 sınırsız demektir (paketiniz izin veriyorsa).</p>
      </div>
      <label v-if="mailboxForm.editing" class="flex items-center gap-2 text-sm text-gray-700">
        <input v-model="mailboxForm.active" type="checkbox" /> Aktif
      </label>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="mailboxForm.open = false">Vazgeç</UiButton>
      <UiButton type="submit" form="mailbox-form" :loading="saving">Kaydet</UiButton>
    </template>
  </UiModal>

  <UiModal v-if="passwordForm.target" :title="`${passwordForm.target.address} şifresi`" @close="passwordForm.target = null">
    <form id="password-form" @submit.prevent="savePassword">
      <label class="label" for="new-pass">Yeni şifre</label>
      <input id="new-pass" v-model="passwordForm.password" type="password" minlength="10" autocomplete="new-password" class="input" required />
      <p class="hint">Açık IMAP oturumları bir sonraki girişte yeni şifreyi ister.</p>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="passwordForm.target = null">Vazgeç</UiButton>
      <UiButton type="submit" form="password-form" :loading="saving">Değiştir</UiButton>
    </template>
  </UiModal>

  <UiModal v-if="aliasForm.open" :title="aliasForm.editing ? aliasForm.editing.source : 'Takma ad ekle'" @close="aliasForm.open = false">
    <form id="alias-form" class="space-y-4" @submit.prevent="saveAlias">
      <div v-if="!aliasForm.editing">
        <label class="label">Adres</label>
        <div class="flex rounded-xl border border-gray-200 bg-white shadow-xs transition focus-within:border-brand-500 focus-within:ring-4 focus-within:ring-brand-500/10">
          <input v-model="aliasForm.localPart" class="min-w-0 flex-1 rounded-l-xl border-0 bg-transparent px-3.5 py-2.5 text-sm text-gray-900 placeholder:text-gray-400 focus:outline-none focus:ring-0" placeholder="satis" required />
          <select v-model.number="aliasForm.domainId" class="rounded-r-xl border-0 border-l border-gray-200 bg-gray-50 py-2.5 pl-3 pr-8 text-sm text-gray-600 focus:outline-none focus:ring-0">
            <option v-for="d in domains" :key="d.id" :value="d.id">@{{ d.name }}</option>
          </select>
        </div>
      </div>
      <div>
        <label class="label" for="alias-dest">Yönlendirilecek adresler</label>
        <textarea id="alias-dest" v-model="aliasForm.destinations" rows="4" class="input" placeholder="ayse@ornek.com.tr&#10;ali@ornek.com.tr" required />
        <p class="hint">Her satıra bir adres. Dış adresler de olabilir.</p>
      </div>
      <label class="flex items-center gap-2 text-sm text-gray-700">
        <input v-model="aliasForm.active" type="checkbox" /> Aktif
      </label>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="aliasForm.open = false">Vazgeç</UiButton>
      <UiButton type="submit" form="alias-form" :loading="saving">Kaydet</UiButton>
    </template>
  </UiModal>

  <ConfirmDialog
    v-if="removing"
    :title="`${removing.label} silinsin mi?`"
    :message="removing.kind === 'mailbox' ? 'Bu adrese gelen posta artık kabul edilmez. Diskteki mesajlar yönetici tarafından ayrıca temizlenir.' : 'Bu adrese gelen posta artık yönlendirilmez.'"
    confirm-label="Sil"
    danger
    :loading="saving"
    @confirm="confirmRemove"
    @cancel="removing = null"
  />
</template>
