<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Icon from '@/components/Icon.vue'
import BrandMark from '@/components/BrandMark.vue'
import ThemePicker from '@/components/ThemePicker.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import { useAuth } from '@/composables/useAuth'
import { useWorkspace } from '@/composables/useWorkspace'
import { useMeta } from '@/composables/useMeta'
import { useTheme } from '@/composables/useTheme'

const auth = useAuth()
const workspace = useWorkspace()
const theme = useTheme()
const { meta, load: loadMeta } = useMeta()
const route = useRoute()
const router = useRouter()
const mobileOpen = ref(false)
const userMenuOpen = ref(false)
const themeMenuOpen = ref(false)

interface NavItem {
  to: string
  label: string
  icon: string
  visible: boolean
}

const tenantNav = computed<NavItem[]>(() => [
  { to: '/', label: 'Genel bakış', icon: 'dashboard', visible: true },
  { to: '/domains', label: 'Alan adları', icon: 'globe', visible: true },
  { to: '/mailboxes', label: 'Posta kutuları', icon: 'inbox', visible: workspace.inboxEnabled.value },
  { to: '/smtp', label: 'SMTP kimlikleri', icon: 'key', visible: workspace.smtpEnabled.value },
  { to: '/deliveries', label: 'Gönderim kaydı', icon: 'send', visible: workspace.smtpEnabled.value },
  { to: '/settings', label: 'Ayarlar', icon: 'settings', visible: true }
])

const platformNav: NavItem[] = [
  { to: '/admin/tenants', label: 'Kuruluşlar', icon: 'building', visible: true },
  { to: '/admin/platform', label: 'Sunucu durumu', icon: 'trend', visible: true }
]

const showTenantNav = computed(() => !auth.isSuperAdmin.value || workspace.selectedTenantId.value !== null)
const initials = computed(() => {
  const name = auth.user.value?.fullName || auth.user.value?.email || '?'
  return name.split(/[\s@.]+/).filter(Boolean).slice(0, 2).map((p) => p[0]?.toUpperCase()).join('')
})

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

function closeMenus() {
  userMenuOpen.value = false
  themeMenuOpen.value = false
}

onMounted(() => {
  loadMeta().catch(() => undefined)
  loadTenant()
  document.addEventListener('click', closeMenus)
})
onBeforeUnmount(() => document.removeEventListener('click', closeMenus))
watch(() => workspace.selectedTenantId.value, loadTenant)
watch(() => route.fullPath, () => {
  mobileOpen.value = false
  closeMenus()
})
</script>

<template>
  <div class="min-h-screen bg-gray-50">
    <transition enter-active-class="transition-opacity duration-200" leave-active-class="transition-opacity duration-200" enter-from-class="opacity-0" leave-to-class="opacity-0">
      <div v-if="mobileOpen" class="fixed inset-0 z-30 bg-gray-950/50 backdrop-blur-sm md:hidden" @click="mobileOpen = false" />
    </transition>

    <aside
      :class="mobileOpen ? 'translate-x-0' : '-translate-x-full'"
      class="fixed inset-y-0 left-0 z-40 flex w-[264px] flex-col border-r border-gray-200/80 bg-white transition-transform duration-300 ease-out md:translate-x-0"
    >
      <div class="flex h-16 shrink-0 items-center justify-between px-5">
        <RouterLink :to="showTenantNav ? '/' : '/admin/tenants'"><BrandMark /></RouterLink>
        <button class="icon-btn md:hidden" aria-label="Menüyü kapat" @click="mobileOpen = false">
          <Icon name="close" class="h-5 w-5" />
        </button>
      </div>

      <nav class="no-scrollbar flex-1 space-y-5 overflow-y-auto px-3 pb-4 pt-2">
        <div v-if="showTenantNav">
          <div class="nav-group-label">Kuruluş</div>
          <div class="space-y-0.5">
            <template v-for="item in tenantNav" :key="item.to">
              <RouterLink v-if="item.visible" :to="item.to" class="nav-link group" :class="isActive(item.to) && 'nav-link-active'">
                <Icon :name="item.icon" class="h-[18px] w-[18px] shrink-0 transition-colors" :class="isActive(item.to) ? 'text-brand-600' : 'text-gray-400 group-hover:text-gray-600'" />
                <span class="flex-1">{{ item.label }}</span>
              </RouterLink>
            </template>
          </div>
        </div>

        <div v-if="auth.isSuperAdmin.value">
          <div class="nav-group-label">Platform</div>
          <div class="space-y-0.5">
            <RouterLink v-for="item in platformNav" :key="item.to" :to="item.to" class="nav-link group" :class="isActive(item.to) && 'nav-link-active'">
              <Icon :name="item.icon" class="h-[18px] w-[18px] shrink-0 transition-colors" :class="isActive(item.to) ? 'text-brand-600' : 'text-gray-400 group-hover:text-gray-600'" />
              <span class="flex-1">{{ item.label }}</span>
            </RouterLink>
          </div>
        </div>
      </nav>

      <div class="shrink-0 p-3">
        <div class="rounded-2xl border border-gray-200/80 bg-gray-50 p-3 text-xs font-medium text-gray-600">
          <div class="flex items-center gap-2">
            <Icon name="shield" class="h-4 w-4 shrink-0 text-brand-500" />
            <span class="truncate">{{ meta?.mailHostname ?? 'MailForge' }}</span>
          </div>
          <div class="mt-2 flex gap-1 pl-6">
            <span v-for="module in meta?.modules ?? []" :key="module" class="nav-badge">{{ module === 'smtp' ? 'SMTP' : 'Gelen kutusu' }}</span>
          </div>
        </div>
      </div>
    </aside>

    <div class="flex min-h-screen flex-col md:pl-[264px]">
      <header class="glass sticky top-0 z-20 flex h-16 shrink-0 items-center gap-3 border-b px-4 md:px-8">
        <button class="icon-btn md:hidden" aria-label="Menü" @click.stop="mobileOpen = true">
          <Icon name="menu" class="h-5 w-5" />
        </button>

        <div class="flex min-w-0 flex-1 items-center gap-2.5">
          <h1 class="truncate text-[15px] font-semibold tracking-tight text-gray-900">
            {{ workspace.tenant.value?.name ?? (auth.isSuperAdmin.value ? 'Platform yönetimi' : '') }}
          </h1>
          <StatusBadge v-if="workspace.tenant.value?.status === 'SUSPENDED'" tone="danger">Askıda</StatusBadge>
          <button v-if="auth.isSuperAdmin.value && workspace.selectedTenantId.value !== null" class="btn-soft btn-sm" @click="leaveTenant">
            <Icon name="back" class="h-3.5 w-3.5" /> Kuruluştan çık
          </button>
        </div>

        <div class="relative">
          <button class="icon-btn" title="Renk teması" aria-label="Renk teması" @click.stop="themeMenuOpen = !themeMenuOpen; userMenuOpen = false">
            <Icon name="palette" class="h-[18px] w-[18px]" />
          </button>
          <transition enter-active-class="transition duration-150 ease-out" leave-active-class="transition duration-100 ease-in" enter-from-class="opacity-0 -translate-y-1 scale-95" leave-to-class="opacity-0 scale-95">
            <div v-if="themeMenuOpen" class="absolute right-0 mt-2 w-72 origin-top-right rounded-2xl border border-gray-200/80 bg-white p-4 shadow-lg" @click.stop>
              <ThemePicker compact />
            </div>
          </transition>
        </div>
        <button class="icon-btn" :title="`${theme.label()} (değiştirmek için tıklayın)`" :aria-label="theme.label()" @click="theme.cycle()">
          <Icon :name="theme.icon()" class="h-[18px] w-[18px]" />
        </button>

        <div class="h-6 w-px bg-gray-200" />

        <div class="relative">
          <button class="flex items-center gap-2.5 rounded-xl py-1.5 pl-1.5 pr-2 transition hover:bg-gray-100" @click.stop="userMenuOpen = !userMenuOpen; themeMenuOpen = false">
            <span class="logo-mark h-9 w-9 shrink-0 rounded-xl text-xs font-bold">{{ initials }}</span>
            <span class="hidden text-left leading-tight sm:block">
              <span class="block text-[13px] font-semibold text-gray-900">{{ auth.user.value?.fullName || auth.user.value?.email }}</span>
              <span class="block text-[11px] text-gray-500">{{ auth.isSuperAdmin.value ? 'Süper Admin' : workspace.tenant.value?.name }}</span>
            </span>
            <Icon name="chevron" class="hidden h-4 w-4 text-gray-400 transition-transform sm:block" :class="userMenuOpen && 'rotate-180'" />
          </button>
          <transition enter-active-class="transition duration-150 ease-out" leave-active-class="transition duration-100 ease-in" enter-from-class="opacity-0 -translate-y-1 scale-95" leave-to-class="opacity-0 scale-95">
            <div v-if="userMenuOpen" class="absolute right-0 mt-2 w-60 origin-top-right overflow-hidden rounded-2xl border border-gray-200/80 bg-white p-1.5 shadow-lg" @click.stop>
              <div class="border-b border-gray-100 px-3 py-2.5">
                <div class="truncate text-sm font-semibold text-gray-900">{{ auth.user.value?.fullName || '—' }}</div>
                <div class="truncate text-xs text-gray-500">{{ auth.user.value?.email }}</div>
              </div>
              <RouterLink to="/account" class="mt-1 flex items-center gap-2.5 rounded-xl px-3 py-2 text-sm text-gray-700 transition hover:bg-gray-100">
                <Icon name="user" class="h-4 w-4 text-gray-400" /> Hesabım
              </RouterLink>
              <button class="flex w-full items-center gap-2.5 rounded-xl px-3 py-2 text-sm text-red-600 transition hover:bg-red-50" @click="logout">
                <Icon name="logout" class="h-4 w-4" /> Çıkış yap
              </button>
            </div>
          </transition>
        </div>
      </header>

      <main class="mx-auto w-full max-w-6xl flex-1 px-4 py-8 md:px-8">
        <RouterView :key="String(workspace.selectedTenantId.value)" />
      </main>
    </div>
  </div>
</template>
