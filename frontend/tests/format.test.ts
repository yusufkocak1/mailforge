import { describe, expect, it } from 'vitest'
import { formatLimit, formatQuota, percent } from '@/utils/format'
import { deliveryQueryString } from '@/api/endpoints'
import { errorMessage } from '@/composables/useToast'
import { ApiError } from '@/api/client'

describe('format helpers', () => {
  it('shows zero limits as unlimited', () => {
    expect(formatLimit(0, 'dk')).toBe('Sınırsız')
    expect(formatLimit(1500, 'sa')).toBe('1.500 / sa')
  })

  it('formats quotas in MB and GB', () => {
    expect(formatQuota(0)).toBe('Sınırsız')
    expect(formatQuota(512)).toBe('512 MB')
    expect(formatQuota(1536)).toBe('1,5 GB')
  })

  it('caps percentages', () => {
    expect(percent(50, 200)).toBe(25)
    expect(percent(500, 200)).toBe(100)
    expect(percent(5, 0)).toBe(0)
  })
})

describe('delivery query', () => {
  it('skips empty values', () => {
    expect(deliveryQueryString({ status: '', q: 'a@b.c', page: 0 })).toBe('?q=a%40b.c&page=0')
    expect(deliveryQueryString({})).toBe('')
  })
})

describe('error messages', () => {
  it('maps known codes to Turkish text and keeps unknown server messages', () => {
    expect(errorMessage(new ApiError(409, 'DOMAIN_TAKEN', 'x'))).toBe('Bu alan adı başka bir kuruluşta kayıtlı.')
    expect(errorMessage(new ApiError(400, 'OTHER', 'Server says no'))).toBe('Server says no')
    expect(errorMessage(new Error('boom'))).toBe('Beklenmeyen bir hata oluştu.')
  })
})
