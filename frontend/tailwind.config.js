/** @type {import('tailwindcss').Config} */

/**
 * Same token model as PostForge: the palette is bound to CSS variables
 * (style.css), so color themes and dark mode only swap variables.
 */
const withVar = (name) => `rgb(var(${name}) / <alpha-value>)`
const scale = (prefix, steps) => Object.fromEntries(steps.map((s) => [s, withVar(`--${prefix}-${s}`)]))
const STEPS = ['50', '100', '200', '300', '400', '500', '600', '700', '800', '900', '950']

export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{vue,ts}'],
  theme: {
    extend: {
      colors: {
        white: withVar('--surface'),
        gray: scale('gray', STEPS),
        brand: scale('brand', STEPS),
        status: {
          good: '#0aac23',
          warning: '#fbb315',
          critical: '#dc3c3d'
        }
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'sans-serif'],
        mono: ['JetBrains Mono', 'SFMono-Regular', 'Menlo', 'Consolas', 'monospace']
      },
      borderRadius: {
        xl: '0.875rem',
        '2xl': '1.125rem',
        '3xl': '1.5rem'
      },
      boxShadow: {
        xs: '0 1px 2px 0 rgb(var(--shadow) / 0.06)',
        sm: '0 1px 2px 0 rgb(var(--shadow) / 0.06), 0 1px 3px 0 rgb(var(--shadow) / 0.08)',
        DEFAULT: '0 2px 4px -1px rgb(var(--shadow) / 0.06), 0 4px 12px -2px rgb(var(--shadow) / 0.10)',
        md: '0 4px 8px -2px rgb(var(--shadow) / 0.08), 0 10px 24px -4px rgb(var(--shadow) / 0.12)',
        lg: '0 8px 16px -4px rgb(var(--shadow) / 0.10), 0 20px 40px -8px rgb(var(--shadow) / 0.16)',
        glow: '0 8px 24px -6px rgb(var(--brand-500) / 0.45)'
      },
      keyframes: {
        'fade-up': {
          from: { opacity: '0', transform: 'translateY(6px)' },
          to: { opacity: '1', transform: 'translateY(0)' }
        },
        'fade-in': { from: { opacity: '0' }, to: { opacity: '1' } },
        'scale-in': {
          from: { opacity: '0', transform: 'translateY(8px) scale(.97)' },
          to: { opacity: '1', transform: 'translateY(0) scale(1)' }
        },
        shimmer: { '100%': { transform: 'translateX(100%)' } }
      },
      animation: {
        'fade-up': 'fade-up .35s cubic-bezier(.16,1,.3,1) both',
        'fade-in': 'fade-in .25s ease both',
        'scale-in': 'scale-in .2s cubic-bezier(.16,1,.3,1) both'
      }
    }
  },
  plugins: []
}
