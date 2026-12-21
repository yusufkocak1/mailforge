export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly fields: Record<string, string> = {}
  ) {
    super(message)
  }
}

type TokenProvider = () => string | null
type TenantProvider = () => number | null
type UnauthorizedHandler = () => void

let tokenProvider: TokenProvider = () => null
let tenantProvider: TenantProvider = () => null
let onUnauthorized: UnauthorizedHandler = () => {}

export function configureClient(options: {
  token: TokenProvider
  tenant: TenantProvider
  unauthorized: UnauthorizedHandler
}) {
  tokenProvider = options.token
  tenantProvider = options.tenant
  onUnauthorized = options.unauthorized
}

const BASE = import.meta.env.VITE_API_BASE_URL ?? '/api'

function headers(json: boolean): Record<string, string> {
  const result: Record<string, string> = { Accept: 'application/json' }
  if (json) result['Content-Type'] = 'application/json'
  const token = tokenProvider()
  if (token) result.Authorization = `Bearer ${token}`
  const tenant = tenantProvider()
  if (tenant != null) result['X-Tenant-Id'] = String(tenant)
  return result
}

export async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await fetch(BASE + path, {
    method,
    headers: headers(body !== undefined),
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  if (response.status === 204) return undefined as T
  const text = await response.text()
  const data = text ? JSON.parse(text) : undefined
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith('/auth/')) onUnauthorized()
    throw new ApiError(
      response.status,
      data?.code ?? 'UNKNOWN',
      data?.error ?? response.statusText,
      data?.fields ?? {}
    )
  }
  return data as T
}

export async function download(path: string, filename: string): Promise<void> {
  const response = await fetch(BASE + path, { headers: headers(false) })
  if (!response.ok) throw new ApiError(response.status, 'DOWNLOAD_FAILED', response.statusText)
  const url = URL.createObjectURL(await response.blob())
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}

export const http = {
  get: <T>(path: string) => request<T>('GET', path),
  post: <T>(path: string, body: unknown = {}) => request<T>('POST', path, body),
  put: <T>(path: string, body: unknown = {}) => request<T>('PUT', path, body),
  delete: <T = void>(path: string) => request<T>('DELETE', path)
}
