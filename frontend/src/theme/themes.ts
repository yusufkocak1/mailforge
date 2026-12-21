export type Step = '50' | '100' | '200' | '300' | '400' | '500' | '600' | '700' | '800' | '900' | '950'
export type ColorScale = Record<Step, string>
export type Mode = 'light' | 'dark'

interface Neutral {
  surface: string
  gray: ColorScale
  shadow: string
}

export interface Accent {
  id: string
  label: string
  description: string
  warm: boolean
  neutral: 'sand' | 'slate'
  brand: ColorScale
  /** Hand-tuned dark scale; derived from the light one when absent. */
  brandDark?: ColorScale
  /** Primary button and logo gradient: three stops, then three for hover. */
  gradient: [string, string, string]
  gradientHover: [string, string, string]
  /** Sign-in brand panel: background stops and the tinted text colors on it. */
  panel: [string, string, string]
  panelText: string
  panelMuted: string
  /** Soft light spots on the sign-in panel (RGB triplets). */
  aurora: [string, string, string]
}

const STEPS: Step[] = ['50', '100', '200', '300', '400', '500', '600', '700', '800', '900', '950']

const NEUTRALS: Record<'sand' | 'slate', Record<Mode, Neutral>> = {
  slate: {
    light: {
      surface: '255 255 255',
      shadow: '15 23 42',
      gray: {
        50: '248 250 252', 100: '241 245 249', 200: '228 233 240', 300: '203 213 225', 400: '148 163 184',
        500: '100 116 139', 600: '71 85 105', 700: '51 65 85', 800: '30 41 59', 900: '15 23 42', 950: '2 6 23'
      }
    },
    dark: {
      surface: '19 24 36',
      shadow: '0 0 0',
      gray: {
        50: '10 13 20', 100: '28 34 48', 200: '39 47 64', 300: '55 65 85', 400: '115 127 146',
        500: '143 154 172', 600: '172 182 198', 700: '202 210 223', 800: '226 232 241', 900: '243 246 251', 950: '255 255 255'
      }
    }
  },
  sand: {
    light: {
      surface: '255 255 255',
      shadow: '41 28 18',
      gray: {
        50: '250 247 243', 100: '244 239 233', 200: '232 224 215', 300: '214 203 191', 400: '166 152 139',
        500: '120 106 94', 600: '88 76 66', 700: '67 57 49', 800: '42 35 30', 900: '28 23 19', 950: '15 11 9'
      }
    },
    dark: {
      surface: '30 25 22',
      shadow: '0 0 0',
      gray: {
        50: '17 14 12', 100: '40 34 30', 200: '53 46 41', 300: '72 63 56', 400: '130 119 109',
        500: '158 147 136', 600: '186 176 165', 700: '213 205 195', 800: '234 228 221', 900: '246 242 237', 950: '255 255 255'
      }
    }
  }
}

export const ACCENTS: Accent[] = [
  {
    id: 'terracotta',
    label: 'Kiremit',
    description: 'Sıcak kırmızı-turuncu',
    warm: true,
    neutral: 'sand',
    brand: {
      50: '253 243 237', 100: '251 228 214', 200: '246 199 172', 300: '238 160 120', 400: '226 117 70',
      500: '212 86 40', 600: '190 66 24', 700: '160 52 20', 800: '131 44 20', 900: '107 39 20', 950: '58 20 10'
    },
    gradient: ['#b93a12', '#c94a14', '#d35a17'],
    gradientHover: ['#9c3010', '#b23f12', '#c24e14'],
    panel: ['#2a0f08', '#5a1e0d', '#7c2d12'],
    panelText: '#fde3d4',
    panelMuted: '#f3b08f',
    aurora: ['234 88 12', '245 158 11', '220 38 38']
  },
  {
    id: 'burgundy',
    label: 'Bordo',
    description: 'Koyu şarap kırmızısı',
    warm: true,
    neutral: 'sand',
    brand: {
      50: '253 242 244', 100: '251 228 233', 200: '245 198 208', 300: '236 152 171', 400: '219 97 127',
      500: '195 61 97', 600: '167 40 77', 700: '139 30 64', 800: '115 27 55', 900: '95 25 48', 950: '48 10 23'
    },
    gradient: ['#881337', '#9f1239', '#b3163f'],
    gradientHover: ['#6f0f2d', '#86102f', '#9f1239'],
    panel: ['#1f0710', '#470d22', '#6b1030'],
    panelText: '#fde4ea',
    panelMuted: '#f4a8bb',
    aurora: ['225 29 72', '244 114 182', '251 146 60']
  },
  {
    id: 'earth',
    label: 'Toprak',
    description: 'Karamel ve kahve',
    warm: true,
    neutral: 'sand',
    brand: {
      50: '250 245 238', 100: '243 233 217', 200: '230 211 182', 300: '212 181 138', 400: '190 145 92',
      500: '167 115 61', 600: '144 92 44', 700: '117 72 36', 800: '94 58 31', 900: '76 48 28', 950: '40 24 13'
    },
    gradient: ['#78350f', '#92400e', '#a85d1a'],
    gradientHover: ['#5f2a0c', '#78350f', '#8f4a12'],
    panel: ['#1c1108', '#3a2312', '#5c3a1a'],
    panelText: '#f7e8d3',
    panelMuted: '#ddb98c',
    aurora: ['217 119 6', '234 179 8', '194 65 12']
  },
  {
    id: 'rose',
    label: 'Gül kurusu',
    description: 'Yumuşak, sıcak pembe',
    warm: true,
    neutral: 'sand',
    brand: {
      50: '252 243 242', 100: '248 229 227', 200: '240 204 200', 300: '226 167 160', 400: '205 123 114',
      500: '182 91 83', 600: '160 71 66', 700: '133 57 55', 800: '110 49 48', 900: '92 44 44', 950: '48 21 22'
    },
    gradient: ['#8f3442', '#a3434f', '#b5525b'],
    gradientHover: ['#772b37', '#8f3442', '#a3434f'],
    panel: ['#24100f', '#4a2224', '#6e3139'],
    panelText: '#fbe4e2',
    panelMuted: '#e7aaa6',
    aurora: ['225 113 109', '251 146 60', '236 72 153']
  },
  {
    id: 'indigo',
    label: 'İndigo',
    description: 'PostForge ile birebir, serin',
    warm: false,
    neutral: 'slate',
    brand: {
      50: '238 242 255', 100: '224 231 255', 200: '199 210 254', 300: '165 180 252', 400: '129 140 248',
      500: '99 102 241', 600: '79 70 229', 700: '67 56 202', 800: '55 48 163', 900: '49 46 129', 950: '30 27 75'
    },
    brandDark: {
      50: '33 36 74', 100: '45 49 100', 200: '63 68 141', 300: '99 102 241', 400: '124 134 247',
      500: '129 140 248', 600: '139 149 250', 700: '175 184 253', 800: '199 210 254', 900: '224 231 255', 950: '238 242 255'
    },
    gradient: ['#6366f1', '#7c3aed', '#8b5cf6'],
    gradientHover: ['#4f46e5', '#6d28d9', '#7c3aed'],
    panel: ['#1e1b4b', '#312e81', '#4c1d95'],
    panelText: '#e0e7ff',
    panelMuted: '#a5b4fc',
    aurora: ['99 102 241', '168 85 247', '236 72 153']
  }
]

export const DEFAULT_ACCENT_ID = 'terracotta'

export function findAccent(id: string | null | undefined): Accent {
  return ACCENTS.find((a) => a.id === id) ?? ACCENTS.find((a) => a.id === DEFAULT_ACCENT_ID)!
}

function parse(triplet: string): number[] {
  return triplet.split(' ').map(Number)
}

function mix(a: string, b: string, weight: number): string {
  const x = parse(a)
  const y = parse(b)
  return x.map((v, i) => Math.round(v * weight + y[i] * (1 - weight))).join(' ')
}

/** Dark mode reverses the scale: low steps become tinted surfaces, high steps light text. */
export function darkScale(accent: Accent): ColorScale {
  if (accent.brandDark) return accent.brandDark
  const b = accent.brand
  const surface = NEUTRALS[accent.neutral].dark.surface
  return {
    50: mix(b[700], surface, 0.25),
    100: mix(b[700], surface, 0.4),
    200: mix(b[600], surface, 0.6),
    300: b[500],
    400: b[400],
    500: b[400],
    600: mix(b[400], b[300], 0.5),
    700: b[300],
    800: b[200],
    900: b[100],
    950: b[50]
  }
}

export function themeVariables(accent: Accent, mode: Mode): Record<string, string> {
  const neutral = NEUTRALS[accent.neutral][mode]
  const brand = mode === 'dark' ? darkScale(accent) : accent.brand
  const vars: Record<string, string> = {
    '--surface': neutral.surface,
    '--shadow': neutral.shadow,
    '--grad-a': accent.gradient[0],
    '--grad-b': accent.gradient[1],
    '--grad-c': accent.gradient[2],
    '--grad-hover-a': accent.gradientHover[0],
    '--grad-hover-b': accent.gradientHover[1],
    '--grad-hover-c': accent.gradientHover[2],
    '--panel-a': accent.panel[0],
    '--panel-b': accent.panel[1],
    '--panel-c': accent.panel[2],
    '--panel-text': accent.panelText,
    '--panel-muted': accent.panelMuted,
    '--aurora-1': accent.aurora[0],
    '--aurora-2': accent.aurora[1],
    '--aurora-3': accent.aurora[2]
  }
  for (const step of STEPS) {
    vars[`--gray-${step}`] = neutral.gray[step]
    vars[`--brand-${step}`] = brand[step]
  }
  return vars
}

export function rgb(value: string): string {
  return `rgb(${value})`
}
