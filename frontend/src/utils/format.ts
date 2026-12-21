const dateTime = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'medium', timeStyle: 'short' })
const shortDay = new Intl.DateTimeFormat('tr-TR', { weekday: 'short', day: 'numeric' })
const number = new Intl.NumberFormat('tr-TR')

export function formatDateTime(value: string | null | undefined): string {
  return value ? dateTime.format(new Date(value)) : '—'
}

export function formatDay(value: string): string {
  return shortDay.format(new Date(`${value}T12:00:00`))
}

export function formatNumber(value: number): string {
  return number.format(value)
}

export function formatLimit(value: number, unit: string): string {
  return value > 0 ? `${formatNumber(value)} / ${unit}` : 'Sınırsız'
}

export function formatQuota(mb: number): string {
  if (mb <= 0) return 'Sınırsız'
  return mb >= 1024 ? `${(mb / 1024).toLocaleString('tr-TR', { maximumFractionDigits: 1 })} GB` : `${mb} MB`
}

export function percent(part: number, whole: number): number {
  return whole > 0 ? Math.min(100, Math.round((part / whole) * 100)) : 0
}
