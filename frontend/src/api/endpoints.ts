import { http } from './client'
import type {
  Alias, AuditPage, Credential, CredentialInput, CredentialSecret, DeliveryPage, Domain, DomainDetail,
  LoginResponse, Mailbox, Meta, Overview, PlatformHealth, SuspendedCredential, Tenant, TenantInput,
  TotpSetup, User, UserRole, WebhookSettings
} from './types'

export const authApi = {
  login: (email: string, password: string, totpCode?: string) =>
    http.post<LoginResponse>('/auth/login', { email, password, totpCode }),
  me: () => http.get<User>('/me'),
  changePassword: (currentPassword: string, newPassword: string) =>
    http.post<void>('/me/password', { currentPassword, newPassword }),
  totpSetup: () => http.post<TotpSetup>('/me/totp/setup'),
  totpEnable: (code: string) => http.post<void>('/me/totp/enable', { code }),
  totpDisable: (code: string) => http.post<void>('/me/totp/disable', { code })
}

export const metaApi = {
  get: () => http.get<Meta>('/public/meta')
}

export const overviewApi = {
  get: () => http.get<Overview>('/overview')
}

export const domainApi = {
  list: () => http.get<Domain[]>('/domains'),
  get: (id: number) => http.get<DomainDetail>(`/domains/${id}`),
  create: (name: string) => http.post<DomainDetail>('/domains', { name }),
  check: (id: number) => http.post<DomainDetail>(`/domains/${id}/check`),
  rotateDkim: (id: number) => http.post<DomainDetail>(`/domains/${id}/dkim/rotate`),
  remove: (id: number) => http.delete(`/domains/${id}`)
}

export interface MailboxInput {
  localPart: string
  domainId: number
  displayName: string | null
  password: string
  quotaMb: number
}

export const mailboxApi = {
  list: () => http.get<Mailbox[]>('/mailboxes'),
  create: (input: MailboxInput) => http.post<Mailbox>('/mailboxes', input),
  update: (id: number, input: { displayName: string | null; quotaMb: number; active: boolean }) =>
    http.put<Mailbox>(`/mailboxes/${id}`, input),
  setPassword: (id: number, password: string) => http.put<void>(`/mailboxes/${id}/password`, { password }),
  remove: (id: number) => http.delete(`/mailboxes/${id}`)
}

export interface AliasInput {
  localPart: string
  domainId: number
  destinations: string[]
  active: boolean
}

export const aliasApi = {
  list: () => http.get<Alias[]>('/aliases'),
  create: (input: AliasInput) => http.post<Alias>('/aliases', input),
  update: (id: number, input: AliasInput) => http.put<Alias>(`/aliases/${id}`, input),
  remove: (id: number) => http.delete(`/aliases/${id}`)
}

export const credentialApi = {
  list: () => http.get<Credential[]>('/smtp-credentials'),
  create: (input: CredentialInput) => http.post<CredentialSecret>('/smtp-credentials', input),
  update: (id: number, input: CredentialInput) => http.put<Credential>(`/smtp-credentials/${id}`, input),
  resetPassword: (id: number) => http.post<CredentialSecret>(`/smtp-credentials/${id}/reset-password`),
  suspend: (id: number, reason?: string) => http.post<Credential>(`/smtp-credentials/${id}/suspend`, { reason }),
  reactivate: (id: number) => http.post<Credential>(`/smtp-credentials/${id}/reactivate`),
  revoke: (id: number) => http.delete(`/smtp-credentials/${id}`)
}

export interface DeliveryQuery {
  status?: string
  q?: string
  from?: string
  to?: string
  page?: number
  size?: number
}

export function deliveryQueryString(query: DeliveryQuery): string {
  const params = new URLSearchParams()
  Object.entries(query).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') params.set(key, String(value))
  })
  const text = params.toString()
  return text ? `?${text}` : ''
}

export const deliveryApi = {
  list: (query: DeliveryQuery) => http.get<DeliveryPage>(`/deliveries${deliveryQueryString(query)}`)
}

export const webhookApi = {
  get: () => http.get<WebhookSettings>('/settings/webhook'),
  update: (url: string | null) => http.put<WebhookSettings>('/settings/webhook', { url }),
  rotate: () => http.post<WebhookSettings>('/settings/webhook/rotate-secret'),
  test: () => http.post<{ status: number; ok: boolean }>('/settings/webhook/test')
}

export const memberApi = {
  list: () => http.get<User[]>('/members'),
  create: (input: { email: string; fullName: string; role: UserRole; password: string }) =>
    http.post<User>('/members', input),
  update: (id: number, input: { role: UserRole; active: boolean }) => http.put<User>(`/members/${id}`, input),
  remove: (id: number) => http.delete(`/members/${id}`)
}

export const auditApi = {
  tenant: (page = 0) => http.get<AuditPage>(`/audit-log?page=${page}`),
  platform: (page = 0) => http.get<AuditPage>(`/admin/audit-log?page=${page}`)
}

export const adminApi = {
  tenants: () => http.get<Tenant[]>('/admin/tenants'),
  createTenant: (input: { tenant: TenantInput; adminEmail?: string; adminName?: string; adminPassword?: string }) =>
    http.post<Tenant>('/admin/tenants', input),
  updateTenant: (id: number, input: TenantInput) => http.put<Tenant>(`/admin/tenants/${id}`, input),
  suspendTenant: (id: number, reason: string) => http.put<Tenant>(`/admin/tenants/${id}/suspend`, { reason }),
  activateTenant: (id: number) => http.put<Tenant>(`/admin/tenants/${id}/activate`),
  health: () => http.get<PlatformHealth>('/admin/health'),
  suspendedCredentials: () => http.get<SuspendedCredential[]>('/admin/suspended-credentials'),
  forceVerifyDomain: (id: number) => http.post<Domain>(`/admin/domains/${id}/force-verify`)
}

export const tenantApi = {
  current: () => http.get<Tenant>('/tenant')
}
