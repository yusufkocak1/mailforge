/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{vue,ts}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Inter Variable"', 'ui-sans-serif', 'system-ui', 'sans-serif'],
        mono: ['ui-monospace', 'SFMono-Regular', 'Menlo', 'monospace']
      },
      colors: {
        brand: {
          50: '#eff4ff',
          100: '#dbe6fe',
          200: '#bfd3fe',
          500: '#3b6cf6',
          600: '#2554e8',
          700: '#1d43d1',
          800: '#1e39a8',
          900: '#1e3584',
          950: '#0f1a45'
        },
        status: {
          good: '#0aac23',
          warning: '#fbb315',
          critical: '#dc3c3d'
        }
      },
      boxShadow: {
        card: '0 1px 2px rgba(15, 23, 42, 0.04), 0 1px 3px rgba(15, 23, 42, 0.06)'
      }
    }
  },
  plugins: []
}
