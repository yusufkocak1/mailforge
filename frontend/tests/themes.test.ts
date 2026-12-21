import { describe, expect, it } from 'vitest'
import { ACCENTS, DEFAULT_ACCENT_ID, darkScale, findAccent, themeVariables } from '@/theme/themes'

function luminance(hex: string): number {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map((c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4))
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

function contrastWithWhite(hex: string): number {
  return 1.05 / (luminance(hex) + 0.05)
}

describe('color themes', () => {
  it('defaults to a warm theme and falls back to it for unknown ids', () => {
    expect(findAccent(null).id).toBe(DEFAULT_ACCENT_ID)
    expect(findAccent('nope').warm).toBe(true)
    expect(ACCENTS.filter((a) => a.warm).length).toBeGreaterThanOrEqual(4)
    expect(ACCENTS.filter((a) => !a.warm).length).toBeGreaterThanOrEqual(4)
  })

  it('keeps white button text readable on every gradient stop', () => {
    for (const accent of ACCENTS) {
      for (const stop of [...accent.gradient, ...accent.gradientHover]) {
        expect(contrastWithWhite(stop), `${accent.id} ${stop}`).toBeGreaterThanOrEqual(4)
      }
    }
  })

  it('sets every token in both modes', () => {
    for (const accent of ACCENTS) {
      for (const mode of ['light', 'dark'] as const) {
        const vars = themeVariables(accent, mode)
        expect(vars['--brand-700']).toMatch(/^\d+ \d+ \d+$/)
        expect(vars['--gray-950']).toMatch(/^\d+ \d+ \d+$/)
        expect(vars['--grad-a']).toMatch(/^#/)
      }
    }
  })

  it('reverses the brand scale for dark mode', () => {
    const dark = darkScale(findAccent('terracotta'))
    const sum = (v: string) => v.split(' ').map(Number).reduce((a, b) => a + b, 0)
    expect(sum(dark['50'])).toBeLessThan(sum(dark['900']))
  })
})
