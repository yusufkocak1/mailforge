import { computed, ref } from 'vue'
import { tenantApi } from '@/api/endpoints'
import type { Tenant } from '@/api/types'

const SELECTED_KEY = 'mailforge.selectedTenant'

const selectedTenantId = ref<number | null>(readSelected())
const tenant = ref<Tenant | null>(null)

function readSelected(): number | null {
  const raw = localStorage.getItem(SELECTED_KEY)
  return raw ? Number(raw) : null
}

/** The organization the panel is working on; a super admin switches between them. */
export function useWorkspace() {
  const hasTenant = computed(() => tenant.value !== null)
  const smtpEnabled = computed(() => tenant.value?.smtpEnabled ?? false)
  const inboxEnabled = computed(() => tenant.value?.inboxEnabled ?? false)

  function select(id: number | null) {
    selectedTenantId.value = id
    if (id === null) localStorage.removeItem(SELECTED_KEY)
    else localStorage.setItem(SELECTED_KEY, String(id))
    tenant.value = null
  }

  async function load() {
    try {
      tenant.value = await tenantApi.current()
    } catch {
      tenant.value = null
    }
    return tenant.value
  }

  function reset() {
    select(null)
  }

  return { selectedTenantId, tenant, hasTenant, smtpEnabled, inboxEnabled, select, load, reset }
}
