<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { adminApi, domainApi } from '@/api/endpoints'
import type { DnsRecord, DomainDetail } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import CopyField from '@/components/ui/CopyField.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import Icon from '@/components/Icon.vue'
import { useAuth } from '@/composables/useAuth'
import { useToast } from '@/composables/useToast'
import { formatDateTime } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const toast = useToast()
const id = Number(route.params.id)

const detail = ref<DomainDetail | null>(null)
const checking = ref(false)
const confirm = ref<'rotate' | 'delete' | null>(null)
const busy = ref(false)

const PURPOSE: Record<DnsRecord['purpose'], { title: string; text: string }> = {
  verification: { title: 'Sahiplik doğrulama', text: 'Alan adının size ait olduğunu kanıtlar. Doğrulanana kadar gönderim ve teslim alma kapalıdır.' },
  mx: { title: 'Gelen posta (MX)', text: 'Bu alana gelen e-postaları MailForge’a yönlendirir.' },
  spf: { title: 'SPF', text: 'Sunucumuzun bu alan adına gönderim yetkisi olduğunu bildirir. Mevcut bir SPF kaydınız varsa yenisini eklemeyin; "a:" kısmını mevcut kayda ekleyin.' },
  dkim: { title: 'DKIM', text: 'Giden e-postaların imzasını doğrulamak için açık anahtar.' },
  dmarc: { title: 'DMARC (önerilen)', text: 'SPF ve DKIM sonuçlarına göre alıcı sunucuların ne yapacağını belirtir.' },
  autoconfig: { title: 'Otomatik ayar: Thunderbird', text: 'Thunderbird ve Android’deki Thunderbird/K-9, yalnızca adres ve şifreyle hesabı kendisi kurar. Cloudflare kullanıyorsanız proxy kapalı (gri bulut) olmalıdır.' },
  autodiscover: { title: 'Otomatik ayar: Outlook', text: 'Outlook, yalnızca adres ve şifreyle hesabı kendisi kurar. Cloudflare kullanıyorsanız proxy kapalı (gri bulut) olmalıdır.' }
}

const domain = computed(() => detail.value?.domain)

async function load() {
  try {
    detail.value = await domainApi.get(id)
  } catch (e) {
    toast.error(e)
  }
}

async function check() {
  checking.value = true
  try {
    detail.value = await domainApi.check(id)
    toast.info('DNS kayıtları kontrol edildi. Yeni kayıtların yayılması birkaç dakika sürebilir.')
  } catch (e) {
    toast.error(e)
  } finally {
    checking.value = false
  }
}

async function forceVerify() {
  try {
    await adminApi.forceVerifyDomain(id)
    await load()
    toast.success('Alan adı elle doğrulandı.')
  } catch (e) {
    toast.error(e)
  }
}

async function runConfirmed() {
  busy.value = true
  try {
    if (confirm.value === 'rotate') {
      detail.value = await domainApi.rotateDkim(id)
      toast.success('Yeni DKIM anahtarı üretildi. Yeni TXT kaydını yayımlayın.')
    } else if (confirm.value === 'delete') {
      await domainApi.remove(id)
      toast.success('Alan adı silindi.')
      router.push({ name: 'domains' })
    }
    confirm.value = null
  } catch (e) {
    toast.error(e)
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-if="detail && domain">
    <RouterLink to="/domains" class="mb-3 inline-flex items-center gap-1.5 text-sm text-gray-500 transition hover:text-gray-900">
      <Icon name="back" class="h-4 w-4" /> Alan adları
    </RouterLink>
    <PageHeader :title="domain.name" :description="`Son kontrol: ${formatDateTime(domain.lastCheckedAt)}`">
      <template #actions>
        <StatusBadge :tone="domain.verified ? 'success' : 'warning'">{{ domain.verified ? 'Doğrulandı' : 'Doğrulama bekliyor' }}</StatusBadge>
        <UiButton v-if="auth.isSuperAdmin.value && !domain.verified" variant="secondary" icon="shield" @click="forceVerify">Elle doğrula</UiButton>
        <UiButton icon="refresh" :loading="checking" @click="check">DNS’i kontrol et</UiButton>
      </template>
    </PageHeader>

    <div class="mb-6 flex items-start gap-3 alert-info">
      <Icon name="info" class="h-[18px] w-[18px] mt-0.5 shrink-0 text-brand-600" />
      <p>Aşağıdaki kayıtları alan adınızın DNS yönetim paneline ekleyin. Cloudflare kullanıyorsanız MX hedefi için proxy kapalı (gri bulut) olmalıdır.</p>
    </div>

    <div class="space-y-4">
      <section v-for="record in detail.records" :key="record.purpose" class="card p-5">
        <div class="mb-4 flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 class="section-title">{{ PURPOSE[record.purpose].title }}</h2>
            <p class="mt-0.5 max-w-2xl text-sm text-gray-500">{{ PURPOSE[record.purpose].text }}</p>
          </div>
          <StatusBadge :tone="record.ok ? 'success' : record.required ? 'warning' : 'neutral'">
            {{ record.ok ? 'Bulundu' : record.required ? 'Bekleniyor' : 'İsteğe bağlı' }}
          </StatusBadge>
        </div>
        <div class="grid gap-3 md:grid-cols-[90px_minmax(0,1fr)_minmax(0,2fr)]">
          <div>
            <span class="mb-1 block text-xs font-medium text-gray-500">Tür</span>
            <div class="copy-field px-3.5 py-2.5 font-mono text-[13px] text-gray-800">
              {{ record.type }}<template v-if="record.priority !== null"> · {{ record.priority }}</template>
            </div>
          </div>
          <CopyField label="Ad (host)" :value="record.host" />
          <CopyField label="Değer" :value="record.value" :multiline="record.purpose === 'dkim'" />
        </div>
      </section>
    </div>

    <section v-if="auth.isAdmin.value" class="card-flush mt-8 divide-y divide-gray-100">
      <div class="flex flex-wrap items-center justify-between gap-4 p-5">
        <div>
          <h3 class="section-title">DKIM anahtarını yenile</h3>
          <p class="mt-0.5 text-sm text-gray-500">Seçici: <span class="font-mono text-[13px]">{{ domain.dkimSelector }}</span>. Yeni anahtar hemen kullanılmaya başlanır; yeni TXT kaydını yayımlamanız gerekir.</p>
        </div>
        <UiButton variant="secondary" @click="confirm = 'rotate'">Yenile</UiButton>
      </div>
      <div class="flex flex-wrap items-center justify-between gap-4 p-5">
        <div>
          <h3 class="text-sm font-semibold text-red-700">Alan adını sil</h3>
          <p class="mt-0.5 text-sm text-gray-500">Önce bu alandaki posta kutularını silmelisiniz. Bu alandan gönderim hemen durur.</p>
        </div>
        <UiButton variant="danger" icon="trash" @click="confirm = 'delete'">Sil</UiButton>
      </div>
    </section>

    <ConfirmDialog
      v-if="confirm"
      :title="confirm === 'rotate' ? 'DKIM anahtarı yenilensin mi?' : 'Alan adı silinsin mi?'"
      :message="confirm === 'rotate' ? 'Eski anahtar devreden çıkar. DNS’e yeni kaydı ekleyene kadar alıcılar imzayı doğrulayamaz.' : 'Bu işlem geri alınamaz.'"
      :confirm-label="confirm === 'rotate' ? 'Yenile' : 'Sil'"
      :danger="confirm === 'delete'"
      :require-text="confirm === 'delete' ? domain.name : undefined"
      :loading="busy"
      @confirm="runConfirmed"
      @cancel="confirm = null"
    />
  </div>
  <div v-else class="skeleton h-64 rounded-2xl" />
</template>
