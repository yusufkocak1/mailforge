<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { credentialApi, domainApi } from '@/api/endpoints'
import type { Credential, CredentialSecret, Domain } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import SecretOnce from '@/components/ui/SecretOnce.vue'
import SmtpConnectionCard from '@/components/SmtpConnectionCard.vue'
import { useAuth } from '@/composables/useAuth'
import { useToast } from '@/composables/useToast'
import { formatDateTime, formatLimit } from '@/utils/format'

const auth = useAuth()
const toast = useToast()

const credentials = ref<Credential[]>([])
const domains = ref<Domain[]>([])
const loading = ref(true)
const saving = ref(false)
const issued = ref<CredentialSecret | null>(null)
const expanded = ref<number | null>(null)
const action = ref<{ kind: 'reset' | 'revoke' | 'suspend'; credential: Credential } | null>(null)

const form = reactive({
  open: false,
  editing: null as Credential | null,
  name: '',
  domainIds: [] as number[],
  perMinuteLimit: 60,
  perHourLimit: 1000,
  perDayLimit: 10000,
  allowedIps: ''
})

const STATUS = {
  ACTIVE: { tone: 'success', label: 'Aktif' },
  SUSPENDED: { tone: 'danger', label: 'Askıda' },
  REVOKED: { tone: 'neutral', label: 'İptal' }
} as const

const domainName = (id: number) => domains.value.find((d) => d.id === id)?.name ?? `#${id}`

async function load() {
  loading.value = true
  try {
    ;[credentials.value, domains.value] = await Promise.all([credentialApi.list(), domainApi.list()])
  } catch (e) {
    toast.error(e)
  } finally {
    loading.value = false
  }
}

function open(credential: Credential | null) {
  Object.assign(form, {
    open: true,
    editing: credential,
    name: credential?.name ?? '',
    domainIds: credential ? [...credential.domainIds] : [],
    perMinuteLimit: credential?.perMinuteLimit ?? 60,
    perHourLimit: credential?.perHourLimit ?? 1000,
    perDayLimit: credential?.perDayLimit ?? 10000,
    allowedIps: credential?.allowedIps?.split(',').join('\n') ?? ''
  })
}

async function save() {
  saving.value = true
  const input = {
    name: form.name,
    domainIds: form.domainIds,
    perMinuteLimit: form.perMinuteLimit,
    perHourLimit: form.perHourLimit,
    perDayLimit: form.perDayLimit,
    allowedIps: form.allowedIps.trim() || null
  }
  try {
    if (form.editing) {
      await credentialApi.update(form.editing.id, input)
      toast.success('Kimlik güncellendi.')
    } else {
      issued.value = await credentialApi.create(input)
    }
    form.open = false
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function runAction() {
  if (!action.value) return
  saving.value = true
  const { kind, credential } = action.value
  try {
    if (kind === 'reset') issued.value = await credentialApi.resetPassword(credential.id)
    if (kind === 'revoke') {
      await credentialApi.revoke(credential.id)
      toast.success('Kimlik iptal edildi.')
    }
    if (kind === 'suspend') {
      await credentialApi.suspend(credential.id)
      toast.success('Kimlik askıya alındı.')
    }
    action.value = null
    await load()
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

async function reactivate(credential: Credential) {
  try {
    await credentialApi.reactivate(credential.id)
    toast.success('Kimlik yeniden açıldı.')
    await load()
  } catch (e) {
    toast.error(e)
  }
}

onMounted(load)
</script>

<template>
  <PageHeader title="SMTP kimlikleri" description="Her uygulamaya ayrı kimlik verin: sızarsa yalnız o kimliği iptal edersiniz, limit ve kayıt kimlik bazında tutulur.">
    <template #actions>
      <UiButton v-if="auth.isAdmin.value" icon="plus" @click="open(null)">Kimlik oluştur</UiButton>
    </template>
  </PageHeader>

  <div v-if="loading" class="mf-card h-40 animate-pulse bg-slate-100/60" />
  <div v-else-if="credentials.length === 0" class="mf-card">
    <EmptyState icon="key" title="Henüz SMTP kimliği yok" description="Uygulamanız, PostForge ya da CRM için bir kimlik oluşturun.">
      <UiButton v-if="auth.isAdmin.value" icon="plus" @click="open(null)">Kimlik oluştur</UiButton>
    </EmptyState>
  </div>

  <div v-else class="space-y-3">
    <article v-for="credential in credentials" :key="credential.id" class="mf-card">
      <div class="flex flex-wrap items-center gap-4 p-5">
        <div class="min-w-0 flex-1">
          <div class="flex items-center gap-2">
            <h2 class="truncate text-sm font-semibold text-slate-900">{{ credential.name }}</h2>
            <StatusBadge :tone="STATUS[credential.status].tone">{{ STATUS[credential.status].label }}</StatusBadge>
          </div>
          <p class="mf-mono mt-1 text-slate-500">{{ credential.username }}</p>
          <p v-if="credential.suspendedReason" class="mt-1 text-xs text-red-700">{{ credential.suspendedReason }}</p>
        </div>
        <dl class="grid grid-cols-3 gap-6 text-xs">
          <div><dt class="text-slate-500">Dakika</dt><dd class="mt-0.5 font-medium text-slate-900">{{ formatLimit(credential.perMinuteLimit, 'dk') }}</dd></div>
          <div><dt class="text-slate-500">Saat</dt><dd class="mt-0.5 font-medium text-slate-900">{{ formatLimit(credential.perHourLimit, 'sa') }}</dd></div>
          <div><dt class="text-slate-500">Gün</dt><dd class="mt-0.5 font-medium text-slate-900">{{ formatLimit(credential.perDayLimit, 'gün') }}</dd></div>
        </dl>
        <UiButton size="sm" variant="secondary" class="w-24" @click="expanded = expanded === credential.id ? null : credential.id">
          {{ expanded === credential.id ? 'Kapat' : 'Ayrıntılar' }}
        </UiButton>
      </div>
      <div v-if="expanded === credential.id" class="grid gap-6 border-t border-slate-100 p-5 lg:grid-cols-[2fr_1fr]">
        <SmtpConnectionCard :smtp="credential.smtp" />
        <div class="space-y-4 text-sm">
          <div>
            <p class="text-xs font-medium text-slate-500">İzinli gönderen alanlar</p>
            <p class="mt-1 text-slate-800">{{ credential.domainIds.length ? credential.domainIds.map(domainName).join(', ') : 'Doğrulanmış tüm alan adları' }}</p>
          </div>
          <div>
            <p class="text-xs font-medium text-slate-500">İzinli IP adresleri</p>
            <p class="mt-1 text-slate-800" :class="credential.allowedIps ? 'mf-mono' : ''">{{ credential.allowedIps ?? 'Her yerden' }}</p>
          </div>
          <div>
            <p class="text-xs font-medium text-slate-500">Son kullanım</p>
            <p class="mt-1 text-slate-800">{{ formatDateTime(credential.lastUsedAt) }}</p>
          </div>
          <div v-if="auth.isAdmin.value" class="flex flex-wrap gap-2 pt-2">
            <UiButton size="sm" variant="secondary" @click="open(credential)">Düzenle</UiButton>
            <UiButton size="sm" variant="secondary" @click="action = { kind: 'reset', credential }">Yeni şifre</UiButton>
            <UiButton v-if="credential.status === 'ACTIVE'" size="sm" variant="secondary" icon="pause" @click="action = { kind: 'suspend', credential }">Askıya al</UiButton>
            <UiButton v-else size="sm" variant="secondary" icon="play" @click="reactivate(credential)">Yeniden aç</UiButton>
            <UiButton size="sm" variant="danger" @click="action = { kind: 'revoke', credential }">İptal et</UiButton>
          </div>
        </div>
      </div>
    </article>
  </div>

  <UiModal v-if="form.open" :title="form.editing ? form.editing.name : 'SMTP kimliği oluştur'" width="lg" @close="form.open = false">
    <form id="credential-form" class="space-y-5" @submit.prevent="save">
      <div>
        <label class="mf-label" for="cred-name">Ad</label>
        <input id="cred-name" v-model="form.name" class="mf-input" placeholder="PostForge, Web sitesi, CRM…" required />
      </div>
      <fieldset>
        <legend class="mf-label">İzinli gönderen alanlar</legend>
        <div class="grid gap-2 sm:grid-cols-2">
          <label v-for="d in domains" :key="d.id" class="flex items-center gap-2 rounded-lg px-3 py-2 text-sm ring-1 ring-inset ring-slate-200">
            <input v-model="form.domainIds" type="checkbox" :value="d.id" class="rounded border-slate-300 text-brand-700 focus:ring-brand-600" />
            <span class="flex-1">{{ d.name }}</span>
            <StatusBadge v-if="!d.verified" tone="warning">Doğrulanmadı</StatusBadge>
          </label>
        </div>
        <p class="mf-hint">Hiçbiri seçilmezse kuruluşun doğrulanmış tüm alan adlarından gönderebilir.</p>
      </fieldset>
      <div class="grid gap-4 sm:grid-cols-3">
        <div>
          <label class="mf-label" for="cred-min">Dakika limiti</label>
          <input id="cred-min" v-model.number="form.perMinuteLimit" type="number" min="0" class="mf-input" />
        </div>
        <div>
          <label class="mf-label" for="cred-hour">Saat limiti</label>
          <input id="cred-hour" v-model.number="form.perHourLimit" type="number" min="0" class="mf-input" />
        </div>
        <div>
          <label class="mf-label" for="cred-day">Gün limiti</label>
          <input id="cred-day" v-model.number="form.perDayLimit" type="number" min="0" class="mf-input" />
        </div>
        <p class="mf-hint -mt-2 sm:col-span-3">Limit alıcı sayısıdır; 0 sınırsız demektir. Aşımda gönderim geçici olarak ertelenir (4xx).</p>
      </div>
      <div>
        <label class="mf-label" for="cred-ips">İzinli IP adresleri (isteğe bağlı)</label>
        <textarea id="cred-ips" v-model="form.allowedIps" rows="3" class="mf-input font-mono" placeholder="203.0.113.10&#10;10.0.0.0/8" />
        <p class="mf-hint">Her satıra bir adres ya da CIDR bloğu. Boşsa her yerden bağlanılabilir.</p>
      </div>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="form.open = false">Vazgeç</UiButton>
      <UiButton type="submit" form="credential-form" :loading="saving">{{ form.editing ? 'Kaydet' : 'Oluştur' }}</UiButton>
    </template>
  </UiModal>

  <UiModal v-if="issued" title="SMTP bilgileri hazır" width="lg" @close="issued = null">
    <div class="space-y-5">
      <SecretOnce :value="issued.password" />
      <SmtpConnectionCard :smtp="issued.credential.smtp" />
    </div>
    <template #footer>
      <UiButton @click="issued = null">Kaydettim, kapat</UiButton>
    </template>
  </UiModal>

  <ConfirmDialog
    v-if="action"
    :title="{ reset: 'Yeni şifre üretilsin mi?', revoke: 'Kimlik iptal edilsin mi?', suspend: 'Kimlik askıya alınsın mı?' }[action.kind]"
    :message="{
      reset: 'Eski şifre hemen geçersiz olur; bu kimliği kullanan uygulamaları güncellemeniz gerekir.',
      revoke: 'Bu kimlikle gönderim kalıcı olarak durur. İşlem geri alınamaz.',
      suspend: 'Bu kimlikle gönderim siz yeniden açana kadar reddedilir.'
    }[action.kind]"
    :confirm-label="{ reset: 'Şifre üret', revoke: 'İptal et', suspend: 'Askıya al' }[action.kind]"
    :danger="action.kind !== 'reset'"
    :loading="saving"
    @confirm="runAction"
    @cancel="action = null"
  />
</template>
