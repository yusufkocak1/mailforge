export type UserRole = 'SUPER_ADMIN' | 'TENANT_ADMIN' | 'TENANT_USER'
export type TenantStatus = 'ACTIVE' | 'SUSPENDED'
export type CredentialStatus = 'ACTIVE' | 'SUSPENDED' | 'REVOKED'
export type DeliveryStatus = 'SENT' | 'DEFERRED' | 'BOUNCED' | 'EXPIRED'

export interface User {
  id: number
  email: string
  fullName: string
  role: UserRole
  tenantId: number | null
  totpEnabled: boolean
  active: boolean
  lastLoginAt: string | null
}

export interface LoginResponse {
  token: string
  user: User
}

export interface Meta {
  mailHostname: string
  modules: string[]
  submissionPort: number
  submissionsPort: number
  imapsPort: number
}

export interface Tenant {
  id: number
  name: string
  slug: string
  status: TenantStatus
  planCode: string
  smtpEnabled: boolean
  inboxEnabled: boolean
  dailySendLimit: number
  storageQuotaMb: number
  maxDomains: number
  maxMailboxes: number
  ownerEmail: string | null
  externalSource: string | null
  externalOrgId: string | null
  suspendedReason: string | null
  createdAt: string
}

export interface TenantInput {
  name: string
  slug?: string | null
  planCode?: string | null
  smtpEnabled: boolean
  inboxEnabled: boolean
  dailySendLimit: number
  storageQuotaMb: number
  maxDomains: number
  maxMailboxes: number
  ownerEmail?: string | null
}

export interface Domain {
  id: number
  name: string
  verified: boolean
  active: boolean
  mxOk: boolean
  spfOk: boolean
  dkimOk: boolean
  dmarcOk: boolean
  lastCheckedAt: string | null
  createdAt: string
  dkimSelector: string | null
  mailboxCount: number
}

export interface DnsRecord {
  purpose: 'verification' | 'mx' | 'spf' | 'dkim' | 'dmarc' | 'autoconfig' | 'autodiscover'
  type: string
  host: string
  fqdn: string
  value: string
  priority: number | null
  required: boolean
  ok: boolean
}

export interface DomainDetail {
  domain: Domain
  records: DnsRecord[]
}

export interface Mailbox {
  id: number
  address: string
  domainId: number
  displayName: string | null
  quotaMb: number
  active: boolean
  createdAt: string
}

export interface Alias {
  id: number
  source: string
  domainId: number
  destinations: string[]
  active: boolean
  createdAt: string
}

export interface SmtpSettings {
  host: string
  port: number
  security: string
  sslPort: number
  username: string
}

export interface Credential {
  id: number
  name: string
  username: string
  status: CredentialStatus
  suspendedReason: string | null
  perMinuteLimit: number
  perHourLimit: number
  perDayLimit: number
  allowedIps: string | null
  domainIds: number[]
  lastUsedAt: string | null
  createdAt: string
  smtp: SmtpSettings
}

export interface CredentialInput {
  name: string
  domainIds: number[]
  perMinuteLimit: number
  perHourLimit: number
  perDayLimit: number
  allowedIps: string | null
}

export interface CredentialSecret {
  credential: Credential
  password: string
}

export interface DeliveryRow {
  id: number
  messageId: number
  queueId: string
  messageIdHeader: string | null
  login: string
  sender: string | null
  recipient: string
  status: DeliveryStatus
  dsn: string | null
  detail: string | null
  relay: string | null
  occurredAt: string
}

export interface DeliveryPage {
  items: DeliveryRow[]
  page: number
  size: number
  total: number
}

export interface DayStats {
  day: string
  sent: number
  bounced: number
  deferred: number
}

export interface Overview {
  sentToday: number
  bouncedToday: number
  deferredToday: number
  submittedToday: number
  dailySendLimit: number
  domains: number
  unverifiedDomains: number
  mailboxes: number
  activeCredentials: number
  suspendedCredentials: number
  smtpEnabled: boolean
  inboxEnabled: boolean
  lastSevenDays: DayStats[]
  warnings: string[]
}

export interface WebhookSettings {
  url: string | null
  secret: string | null
}

export interface AuditEntry {
  id: number
  tenantId: number | null
  actor: string
  action: string
  targetType: string | null
  targetId: string | null
  detail: string | null
  ipAddress: string | null
  createdAt: string
}

export interface AuditPage {
  items: AuditEntry[]
  page: number
  total: number
}

export interface PlatformHealth {
  modules: string[]
  mailHostname: string
  database: boolean
  redis: boolean
  maillogUpdatedAt: string | null
  submittedLastHour: number
  deferredLastHour: number
  bouncedLastHour: number
  pendingWebhooks: number
  tenants: number
  activeTenants: number
}

export interface SuspendedCredential {
  id: number
  tenantId: number
  tenantName: string
  name: string
  username: string
  reason: string | null
  lastUsedAt: string | null
}

export interface TotpSetup {
  secret: string
  otpAuthUri: string
}
