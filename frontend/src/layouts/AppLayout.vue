<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '@/components/ui/AppIcon.vue'
import BrandMark from '@/components/BrandMark.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import { useAuth } from '@/composables/useAuth'
import { useWorkspace } from '@/composables/useWorkspace'
import { useMeta } from '@/composables/useMeta'

const auth = useAuth()
const workspace = useWorkspace()
const { meta, load: loadMeta } = useMeta()
const route = useRoute()
const router = useRouter()
const mobileOpen = ref(false)

interface NavItem {
  to: string
  label: string
  icon: string
  visible: boolean
}

const tenantNav = computed<NavItem[]>(() => [
  { to: '/', label: 'Genel bakış', icon: 'overview', visible: true },
  { to: '/domains', label: 'Alan adları', icon: 'globe', visible: true },
  { to: '/mailboxes', label: 'Posta kutuları', icon: 'inbox', visible: workspace.inboxEnabled.value },
  { to: '/smtp', label: 'SMTP kimlikleri', icon: 'key', visible: workspace.smtpEnabled.value },
  { to: '/deliveries', label: 'Gönderim kaydı', icon: 'list', visible: workspace.smtpEnabled.value },
  { to: '/settings', label: 'Ayarlar', icon: 'settings', visible: true }
])

const showTenantNav = computed(() => !auth.isSuperAdmin.value || workspace.selectedTenantId.value !== null)

function isActive(to: string) {
  return to === '/' ? route.path === '/' : route.path.startsWith(to)
}

async function loadTenant() {
  if (showTenantNav.value) await workspace.load()
}

function leaveTenant() {
  workspace.reset()
  router.push({ name: 'admin-tenants' })
}

function logout() {
  auth.logout()
  workspace.reset()
  router.push({ name: 'login' })
}

onMounted(() => {
  loadMeta().catch(() => undefined)
  loadTenant()
})
watch(() => workspace.selectedTenantId.value, loadTenant)
watch(() => route.fullPath, () => (mobileOpen.value = false))
</script>

<template>
  <div class="min-h-screen lg:pl-64">
    <aside
      class="fixed inset-y-0 left-0 z-30 flex w-64 flex-col bg-brand-950 text-slate-300 transition-transform lg:translate-x-0"
      :class="mobileOpen ? 'translate-x-0' : '-translate-x-full'"
    >
      <div class="flex h-16 items-center px-5">
        <BrandMark inverted />
      </div>

      <nav class="flex-1 space-y-6 overflow-y-auto px-3 py-4">
        <div v-if="showTenantNav">
          <p class="px-3 pb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">Kuruluş</p>
          <template v-for="item in tenantNav" :key="item.to">
            <RouterLink
              v-if="item.visible"
              :to="item.to"
              class="group mb-0.5 flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors"
              :class="isActive(item.to) ? 'bg-white/10 text-white' : 'text-slate-400 hover:bg-white/5 hover:text-white'"
            >
              <AppIcon :name="item.icon" :size="18" />
              {{ item.label }}
            </RouterLink>
          </template>
        </div>

        <div v-if="auth.isSuperAdmin.value">
          <p class="px-3 pb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">Platform</p>
          <RouterLink
            v-for="item in [{ to: '/admin/tenants', label: 'Kuruluşlar', icon: 'building' }, { to: '/admin/platform', label: 'Sunucu durumu', icon: 'pulse' }]"
            :key="item.to"
            :to="item.to"
            class="mb-0.5 flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors"
            :class="isActive(item.to) ? 'bg-white/10 text-white' : 'text-slate-400 hover:bg-white/5 hover:text-white'"
          >
            <AppIcon :name="item.icon" :size="18" />
            {{ item.label }}
          </RouterLink>
        </div>
      </nav>

      <div class="border-t border-white/10 p-4">
        <div v-if="meta" class="mb-3 flex flex-wrap gap-1.5">
          <span v-for="module in meta.modules" :key="module" class="rounded bg-white/5 px-1.5 py-0.5 text-[11px] font-medium uppercase tracking-wide text-slate-400">
            {{ module === 'smtp' ? 'SMTP' : 'Gelen kutusu' }}
          </span>
        </div>
        <RouterLink to="/account" class="block truncate text-sm font-medium text-white hover:underline">{{ auth.user.value?.fullName }}</RouterLink>
        <p class="truncate text-xs text-slate-500">{{ auth.user.value?.email }}</p>
        <button class="mt-3 flex items-center gap-2 text-xs font-medium text-slate-400 hover:text-white" @click="logout">
          <AppIcon name="logout" :size="14" /> Çıkış yap
        </button>
      </div>
    </aside>

    <div v-if="mobileOpen" class="fixed inset-0 z-20 bg-slate-900/40 lg:hidden" @click="mobileOpen = false" />

    <header class="sticky top-0 z-10 flex h-16 items-center gap-3 border-b border-slate-200 bg-white/85 px-4 backdrop-blur sm:px-8">
      <button class="rounded-md p-1.5 text-slate-500 hover:bg-slate-100 lg:hidden" aria-label="Menü" @click="mobileOpen = true">
        <AppIcon name="list" />
      </button>
      <div v-if="workspace.tenant.value" class="flex min-w-0 items-center gap-2.5">
        <span class="truncate text-sm font-semibold text-slate-900">{{ workspace.tenant.value.name }}</span>
        <StatusBadge v-if="workspace.tenant.value.status === 'SUSPENDED'" tone="danger">Askıda</StatusBadge>
        <span class="hidden text-xs text-slate-400 sm:inline">{{ workspace.tenant.value.planCode }}</span>
      </div>
      <div class="ml-auto flex items-center gap-2">
        <button
          v-if="auth.isSuperAdmin.value && workspace.selectedTenantId.value !== null"
          class="rounded-lg px-2.5 py-1.5 text-xs font-medium text-brand-700 ring-1 ring-inset ring-brand-200 hover:bg-brand-50"
          @click="leaveTenant"
        >
          Kuruluştan çık
        </button>
        <span v-if="meta" class="hidden items-center gap-1.5 text-xs text-slate-500 md:flex">
          <AppIcon name="shield" :size="14" /> {{ meta.mailHostname }}
        </span>
      </div>
    </header>

    <main class="mx-auto max-w-6xl px-4 py-8 sm:px-8">
      <RouterView :key="String(workspace.selectedTenantId.value)" />
    </main>
  </div>
</template>
