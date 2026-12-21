import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuth } from './composables/useAuth'
import { useWorkspace } from './composables/useWorkspace'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    superAdmin?: boolean
    tenantScoped?: boolean
    module?: 'smtp' | 'inbox'
    title?: string
  }
}

const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'login', component: () => import('./views/LoginView.vue'), meta: { public: true, title: 'Giriş' } },
  {
    path: '/',
    component: () => import('./layouts/AppLayout.vue'),
    children: [
      { path: '', name: 'overview', component: () => import('./views/OverviewView.vue'), meta: { tenantScoped: true, title: 'Genel bakış' } },
      { path: 'domains', name: 'domains', component: () => import('./views/DomainsView.vue'), meta: { tenantScoped: true, title: 'Alan adları' } },
      { path: 'domains/:id', name: 'domain', component: () => import('./views/DomainDetailView.vue'), meta: { tenantScoped: true, title: 'Alan adı' } },
      { path: 'mailboxes', name: 'mailboxes', component: () => import('./views/MailboxesView.vue'), meta: { tenantScoped: true, module: 'inbox', title: 'Posta kutuları' } },
      { path: 'smtp', name: 'credentials', component: () => import('./views/CredentialsView.vue'), meta: { tenantScoped: true, module: 'smtp', title: 'SMTP kimlikleri' } },
      { path: 'deliveries', name: 'deliveries', component: () => import('./views/DeliveriesView.vue'), meta: { tenantScoped: true, module: 'smtp', title: 'Gönderim kaydı' } },
      { path: 'settings', name: 'settings', component: () => import('./views/SettingsView.vue'), meta: { tenantScoped: true, title: 'Ayarlar' } },
      { path: 'account', name: 'account', component: () => import('./views/AccountView.vue'), meta: { title: 'Hesabım' } },
      { path: 'admin/tenants', name: 'admin-tenants', component: () => import('./views/admin/TenantsView.vue'), meta: { superAdmin: true, title: 'Kuruluşlar' } },
      { path: 'admin/platform', name: 'admin-platform', component: () => import('./views/admin/PlatformView.vue'), meta: { superAdmin: true, title: 'Sunucu durumu' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

export const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to) => {
  const auth = useAuth()
  const workspace = useWorkspace()
  if (to.meta.public) return auth.isAuthenticated.value && to.name === 'login' ? { name: 'overview' } : true
  if (!auth.isAuthenticated.value) return { name: 'login', query: { redirect: to.fullPath } }
  if (to.meta.superAdmin && !auth.isSuperAdmin.value) return { name: 'overview' }
  if (to.meta.tenantScoped && auth.isSuperAdmin.value && workspace.selectedTenantId.value === null) {
    return { name: 'admin-tenants' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · MailForge` : 'MailForge'
})
