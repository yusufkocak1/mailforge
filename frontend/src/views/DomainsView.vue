<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { domainApi } from '@/api/endpoints'
import type { Domain } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import DataTable from '@/components/ui/DataTable.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import DnsCheckChips from '@/components/DnsCheckChips.vue'
import { useAuth } from '@/composables/useAuth'
import { useWorkspace } from '@/composables/useWorkspace'
import { useToast } from '@/composables/useToast'
import { formatDateTime } from '@/utils/format'

const router = useRouter()
const auth = useAuth()
const workspace = useWorkspace()
const toast = useToast()

const domains = ref<Domain[]>([])
const loading = ref(true)
const showAdd = ref(false)
const newName = ref('')
const saving = ref(false)

const columns = [
  { key: 'name', label: 'Alan adı' },
  { key: 'status', label: 'Sahiplik' },
  { key: 'dns', label: 'DNS' },
  { key: 'lastCheckedAt', label: 'Son kontrol' },
  { key: 'actions', label: '', align: 'right' as const }
]

async function load() {
  loading.value = true
  try {
    domains.value = await domainApi.list()
  } catch (e) {
    toast.error(e)
  } finally {
    loading.value = false
  }
}

async function add() {
  saving.value = true
  try {
    const detail = await domainApi.create(newName.value)
    toast.success('Alan adı eklendi, şimdi DNS kayıtlarını girin.')
    showAdd.value = false
    newName.value = ''
    router.push({ name: 'domain', params: { id: detail.domain.id } })
  } catch (e) {
    toast.error(e)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <PageHeader title="Alan adları" description="Gönderim ve teslim alma için alan adı sahipliğini doğrulayın, DKIM ve SPF kayıtlarını yayımlayın.">
    <template #actions>
      <UiButton v-if="auth.isAdmin.value" icon="plus" @click="showAdd = true">Alan adı ekle</UiButton>
    </template>
  </PageHeader>

  <div class="mf-card overflow-hidden">
    <DataTable :columns="columns" :rows="domains" :loading="loading">
      <template #cell-name="{ row }">
        <RouterLink :to="`/domains/${row.id}`" class="font-medium text-slate-900 hover:text-brand-700">{{ row.name }}</RouterLink>
      </template>
      <template #cell-status="{ row }">
        <StatusBadge :tone="row.verified ? 'success' : 'warning'">{{ row.verified ? 'Doğrulandı' : 'Doğrulama bekliyor' }}</StatusBadge>
      </template>
      <template #cell-dns="{ row }">
        <DnsCheckChips :domain="row" :show-mx="workspace.inboxEnabled.value" />
      </template>
      <template #cell-lastCheckedAt="{ row }">
        <span class="text-slate-500">{{ formatDateTime(row.lastCheckedAt) }}</span>
      </template>
      <template #cell-actions="{ row }">
        <RouterLink :to="`/domains/${row.id}`" class="text-sm font-medium text-brand-700 hover:underline">DNS kayıtları</RouterLink>
      </template>
      <template #empty>
        <EmptyState icon="globe" title="Henüz alan adı yok" description="İlk alan adınızı ekleyin; DKIM anahtarı otomatik üretilir.">
          <UiButton v-if="auth.isAdmin.value" icon="plus" @click="showAdd = true">Alan adı ekle</UiButton>
        </EmptyState>
      </template>
    </DataTable>
  </div>

  <UiModal v-if="showAdd" title="Alan adı ekle" @close="showAdd = false">
    <form id="add-domain" @submit.prevent="add">
      <label class="mf-label" for="domain-name">Alan adı</label>
      <input id="domain-name" v-model="newName" class="mf-input" placeholder="ornek.com.tr" required autofocus />
      <p class="mf-hint">Alt alan da olabilir (ör. bildirim.ornek.com.tr). Sahipliği DNS TXT kaydıyla doğrulanır.</p>
    </form>
    <template #footer>
      <UiButton variant="secondary" @click="showAdd = false">Vazgeç</UiButton>
      <UiButton type="submit" form="add-domain" :loading="saving">Ekle</UiButton>
    </template>
  </UiModal>
</template>
