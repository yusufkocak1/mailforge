<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { auditApi, memberApi, webhookApi } from '@/api/endpoints'
import type { AuditPage, User, UserRole, WebhookSettings } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import CopyField from '@/components/ui/CopyField.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import { useAuth } from '@/composables/useAuth'
import { useWorkspace } from '@/composables/useWorkspace'
import { useToast } from '@/composables/useToast'
import { formatDateTime } from '@/utils/format'

const auth = useAuth()
const workspace = useWorkspace()
const toast = useToast()

const tab = ref('members')
const tabs = () => [
  { key: 'members', label: 'Ekip' },
  ...(workspace.smtpEnabled.value && auth.isAdmin.value ? [{ key: 'webhook', label: 'Teslim webhook’u' }] : []),
  ...(auth.isAdmin.value ? [{ key: 'audit', label: 'Denetim kaydı' }] : [])
]

const ROLES: Record<UserRole, string> = { SUPER_ADMIN: 'Platform yöneticisi', TENANT_ADMIN: 'Yönetici', TENANT_USER: 'Kullanıcı' }

const members = ref<User[]>([])
const memberForm = reactive({ open: false, email: '', fullName: '', role: 'TENANT_USER' as UserRole, password: '' })
const removing = ref<User | null>(null)
const saving = ref(false)

const webhook = ref<WebhookSettings | null>(null)
const webhookUrl = ref('')
const audit = ref<AuditPage | null>(null)
const auditPage = ref(0)

async function loadMembers() {
  try {
    members.value = await memberApi.list()
  } catch (e) {
    toast.error(e)
  }
}

async function addMember() {
  saving.value = true
  try {
    await memberApi.create({ email: memberForm.email, fullName: memberForm.fullName, role: memberForm.role, password: memberForm.password })
    toast.success('Ekip üyesi eklendi.')
    memberForm.open = false
    await loadMembers()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function updateMember(member: User, role: UserRole, active: boolean) {
  try {
    await memberApi.update(member.id, { role, active })
    await loadMembers()
  } catch (e) {
    toast.error(e)
    await loadMembers()
  }
}

async function removeMember() {
  if (!removing.value) return
  saving.value = true
  try {
    await memberApi.remove(removing.value.id)
    removing.value = null
    await loadMembers()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function loadWebhook() {
  try {
    webhook.value = await webhookApi.get()
    webhookUrl.value = webhook.value.url ?? ''
  } catch (e) {
    toast.error(e)
  }
}

async function saveWebhook() {
  saving.value = true
  try {
    webhook.value = await webhookApi.update(webhookUrl.value.trim() || null)
    toast.success('Webhook kaydedildi.')
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function testWebhook() {
  try {
    const result = await webhookApi.test()
    if (result.ok) toast.success(`Test olayı iletildi (HTTP ${result.status}).`)
    else toast.error(result.status > 0 ? `Uç nokta HTTP ${result.status} döndü.` : 'Uç noktaya ulaşılamadı.')
  } catch (e) {
    toast.error(e)
  }
}

async function rotateSecret() {
  try {
    webhook.value = await webhookApi.rotate()
    toast.success('Yeni imza anahtarı üretildi.')
  } catch (e) {
    toast.error(e)
  }
}

async function loadAudit() {
  try {
    audit.value = await auditApi.tenant(auditPage.value)
  } catch (e) {
    toast.error(e)
  }
}

watch(tab, (value) => {
  if (value === 'webhook' && !webhook.value) loadWebhook()
  if (value === 'audit') loadAudit()
})
watch(auditPage, loadAudit)
onMounted(loadMembers)
</script>

<template>
  <PageHeader title="Ayarlar" description="Ekip üyeleri, teslim bildirimleri ve değişiklik geçmişi." />
  <UiTabs v-model="tab" :tabs="tabs()" />

  <section v-if="tab === 'members'" class="mf-card overflow-hidden">
    <div class="flex items-center justify-between border-b border-slate-100 px-5 py-4">
      <h2 class="text-sm font-semibold text-slate-900">Ekip üyeleri</h2>
      <UiButton v-if="auth.isAdmin.value" size="sm" icon="plus" @click="Object.assign(memberForm, { open: true, email: '', fullName: '', role: 'TENANT_USER', password: '' })">Üye ekle</UiButton>
    </div>
    <ul class="divide-y divide-slate-100">
      <li v-for="member in members" :key="member.id" class="flex flex-wrap items-center gap-4 px-5 py-4">
        <div class="flex h-9 w-9 items-center justify-center rounded-full bg-brand-50 text-sm font-semibold text-brand-800">
          {{ member.fullName.slice(0, 1).toUpperCase() }}
        </div>
        <div class="min-w-0 flex-1">
          <p class="truncate text-sm font-medium text-slate-900">{{ member.fullName }}</p>
          <p class="truncate text-xs text-slate-500">{{ member.email }} · Son giriş {{ formatDateTime(member.lastLoginAt) }}</p>
        </div>
        <StatusBadge v-if="member.totpEnabled" tone="info">2FA</StatusBadge>
        <StatusBadge v-if="!member.active" tone="neutral">Pasif</StatusBadge>
        <template v-if="auth.isAdmin.value && member.id !== auth.user.value?.id">
          <select :value="member.role" class="mf-input w-auto py-1.5" :aria-label="`${member.email} rolü`" @change="updateMember(member, ($event.target as HTMLSelectElement).value as UserRole, member.active)">
            <option value="TENANT_ADMIN">Yönetici</option>
            <option value="TENANT_USER">Kullanıcı</option>
          </select>
          <UiButton size="sm" variant="ghost" @click="updateMember(member, member.role, !member.active)">{{ member.active ? 'Pasifleştir' : 'Etkinleştir' }}</UiButton>
          <UiButton size="sm" variant="ghost" icon="trash" :aria-label="`${member.email} sil`" @click="removing = member" />
        </template>
        <span v-else class="text-xs text-slate-500">{{ ROLES[member.role] }}</span>
      </li>
    </ul>
  </section>

  <section v-else-if="tab === 'webhook' && webhook" class="mf-card space-y-6 p-6">
    <div>
      <h2 class="text-sm font-semibold text-slate-900">Teslim webhook’u</h2>
      <p class="mt-1 max-w-2xl text-sm text-slate-500">
        Her alıcı için teslim edildi, ertelendi ve geri döndü olayları bu adrese JSON olarak POST edilir. İmza:
        <span class="mf-mono">X-MailForge-Signature = sha256=HMAC(anahtar, zaman + "." + gövde)</span>.
        Başarısız çağrılar artan aralıklarla 8 kez yeniden denenir.
      </p>
    </div>
    <form class="flex flex-col gap-3 sm:flex-row" @submit.prevent="saveWebhook">
      <input v-model="webhookUrl" type="url" class="mf-input" placeholder="https://postforge.ornek.com/api/webhooks/mailforge" aria-label="Webhook adresi" />
      <UiButton type="submit" :loading="saving">Kaydet</UiButton>
    </form>
    <div v-if="webhook.secret" class="space-y-3">
      <CopyField label="İmza anahtarı" :value="webhook.secret" />
      <div class="flex gap-2">
        <UiButton size="sm" variant="secondary" :disabled="!webhook.url" @click="testWebhook">Test olayı gönder</UiButton>
        <UiButton size="sm" variant="ghost" icon="refresh" @click="rotateSecret">Anahtarı yenile</UiButton>
      </div>
    </div>
  </section>

  <section v-else-if="tab === 'audit' && audit" class="mf-card overflow-hidden">
    <table class="mf-table">
      <thead class="bg-slate-50/70">
        <tr><th>Zaman</th><th>Kişi</th><th>İşlem</th><th>Ayrıntı</th></tr>
      </thead>
      <tbody class="divide-y divide-slate-100">
        <tr v-for="entry in audit.items" :key="entry.id">
          <td class="whitespace-nowrap text-slate-500">{{ formatDateTime(entry.createdAt) }}</td>
          <td>{{ entry.actor }}</td>
          <td class="mf-mono text-slate-700">{{ entry.action }}</td>
          <td class="max-w-sm truncate text-slate-500" :title="entry.detail ?? ''">{{ entry.detail ?? '—' }}</td>
        </tr>
      </tbody>
    </table>
    <div class="flex justify-end gap-2 border-t border-slate-100 px-4 py-3">
      <UiButton size="sm" variant="secondary" :disabled="auditPage === 0" @click="auditPage--">Önceki</UiButton>
      <UiButton size="sm" variant="secondary" :disabled="(auditPage + 1) * 50 >= audit.total" @click="auditPage++">Sonraki</UiButton>
    </div>
  </section>

  <UiModal v-if="memberForm.open" title="Ekip üyesi ekle" @close="memberForm.open = false">
    <form id="member-form" class="space-y-4" @submit.prevent="addMember">
      <div><label class="mf-label" for="m-name">Ad soyad</label><input id="m-name" v-model="memberForm.fullName" class="mf-input" required /></div>
      <div><label class="mf-label" for="m-email">E-posta</label><input id="m-email" v-model="memberForm.email" type="email" class="mf-input" required /></div>
      <div>
        <label class="mf-label" for="m-role">Rol</label>
        <select id="m-role" v-model="memberForm.role" class="mf-input">
          <option value="TENANT_ADMIN">Yönetici: her şeyi değiştirebilir</option>
          <option value="TENANT_USER">Kullanıcı: yalnız görüntüler</option>
        </select>
      </div>
      <div>
        <label class="mf-label" for="m-pass">Geçici şifre</label>
        <input id="m-pass" v-model="memberForm.password" type="password" minlength="10" autocomplete="new-password" class="mf-input" required />
        <p class="mf-hint">Üye ilk girişten sonra Hesabım sayfasından değiştirebilir.</p>
      </div>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="memberForm.open = false">Vazgeç</UiButton>
      <UiButton type="submit" form="member-form" :loading="saving">Ekle</UiButton>
    </template>
  </UiModal>

  <ConfirmDialog v-if="removing" :title="`${removing.email} kaldırılsın mı?`" message="Üye panele bir daha giriş yapamaz." confirm-label="Kaldır" danger :loading="saving" @confirm="removeMember" @cancel="removing = null" />
</template>
