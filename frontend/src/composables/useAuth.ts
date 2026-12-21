import { computed, ref } from 'vue'
import { authApi } from '@/api/endpoints'
import type { User } from '@/api/types'

const TOKEN_KEY = 'mailforge.token'
const USER_KEY = 'mailforge.user'

const token = ref<string | null>(localStorage.getItem(TOKEN_KEY))
const user = ref<User | null>(readUser())

function readUser(): User | null {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as User) : null
  } catch {
    return null
  }
}

function store(newToken: string | null, newUser: User | null) {
  token.value = newToken
  user.value = newUser
  if (newToken && newUser) {
    localStorage.setItem(TOKEN_KEY, newToken)
    localStorage.setItem(USER_KEY, JSON.stringify(newUser))
  } else {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }
}

export function useAuth() {
  const isAuthenticated = computed(() => !!token.value && !!user.value)
  const isSuperAdmin = computed(() => user.value?.role === 'SUPER_ADMIN')
  const isAdmin = computed(() => user.value?.role === 'SUPER_ADMIN' || user.value?.role === 'TENANT_ADMIN')

  async function login(email: string, password: string, totpCode?: string) {
    const response = await authApi.login(email, password, totpCode || undefined)
    store(response.token, response.user)
    return response.user
  }

  async function refresh() {
    if (!token.value) return
    const fresh = await authApi.me()
    store(token.value, fresh)
  }

  function logout() {
    store(null, null)
  }

  return { token, user, isAuthenticated, isSuperAdmin, isAdmin, login, refresh, logout }
}
