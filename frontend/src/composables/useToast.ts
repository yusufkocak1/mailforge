import { ref } from 'vue'
import { ApiError } from '@/api/client'

export type ToastKind = 'success' | 'error' | 'info'

export interface Toast {
  id: number
  kind: ToastKind
  message: string
}

const toasts = ref<Toast[]>([])
let nextId = 1

const ERROR_MESSAGES: Record<string, string> = {
  INVALID_CREDENTIALS: 'E-posta veya şifre hatalı.',
  TOTP_INVALID: 'Doğrulama kodu hatalı.',
  RATE_LIMITED: 'Çok fazla deneme yapıldı, biraz sonra tekrar deneyin.',
  MODULE_NOT_INSTALLED: 'Bu modül sunucuda kurulu değil.',
  MODULE_NOT_ENABLED: 'Bu modül kuruluşunuz için açık değil.',
  TENANT_SUSPENDED: 'Kuruluş askıya alınmış.',
  DOMAIN_TAKEN: 'Bu alan adı başka bir kuruluşta kayıtlı.',
  ADDRESS_TAKEN: 'Bu adres zaten kullanılıyor.',
  DOMAIN_NOT_VERIFIED: 'Önce alan adı sahipliğini doğrulayın.',
  PLAN_LIMIT: 'Paketinizin limitine ulaştınız.',
  FORBIDDEN: 'Bu işlem için yetkiniz yok.',
  VALIDATION_FAILED: 'Formdaki alanları kontrol edin.'
}

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) return ERROR_MESSAGES[error.code] ?? error.message
  return 'Beklenmeyen bir hata oluştu.'
}

export function useToast() {
  function push(kind: ToastKind, message: string) {
    const id = nextId++
    toasts.value.push({ id, kind, message })
    setTimeout(() => dismiss(id), kind === 'error' ? 6000 : 3500)
  }

  function dismiss(id: number) {
    toasts.value = toasts.value.filter((t) => t.id !== id)
  }

  return {
    toasts,
    dismiss,
    success: (message: string) => push('success', message),
    info: (message: string) => push('info', message),
    error: (error: unknown) => push('error', typeof error === 'string' ? error : errorMessage(error))
  }
}
