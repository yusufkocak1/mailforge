import { createApp } from 'vue'
import App from './App.vue'
import { router } from './router'
import { configureClient } from './api/client'
import { useAuth } from './composables/useAuth'
import { useWorkspace } from './composables/useWorkspace'
import { useTheme } from './composables/useTheme'
import './style.css'

useTheme().init()

const auth = useAuth()
const workspace = useWorkspace()

configureClient({
  token: () => auth.token.value,
  tenant: () => (auth.isSuperAdmin.value ? workspace.selectedTenantId.value : null),
  unauthorized: () => {
    auth.logout()
    if (router.currentRoute.value.name !== 'login') {
      router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    }
  }
})

createApp(App).use(router).mount('#app')
