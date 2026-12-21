<script setup lang="ts">
import { computed, ref } from 'vue'
import type { DayStats } from '@/api/types'
import { formatDay, formatNumber } from '@/utils/format'

const props = defineProps<{ days: DayStats[] }>()

const SERIES = [
  { key: 'sent', label: 'Teslim edildi', color: '#0aac23' },
  { key: 'deferred', label: 'Ertelendi', color: '#fbb315' },
  { key: 'bounced', label: 'Geri döndü', color: '#dc3c3d' }
] as const

const WIDTH = 640
const HEIGHT = 220
const PAD = { top: 12, right: 8, bottom: 28, left: 40 }
const GAP = 2

const showTable = ref(false)
const hovered = ref<number | null>(null)

const plotHeight = HEIGHT - PAD.top - PAD.bottom
const plotWidth = WIDTH - PAD.left - PAD.right

const maxTotal = computed(() => Math.max(1, ...props.days.map((d) => d.sent + d.deferred + d.bounced)))

const ticks = computed(() => {
  const raw = maxTotal.value / 4
  const magnitude = Math.pow(10, Math.floor(Math.log10(Math.max(raw, 1))))
  const step = [1, 2, 5, 10].map((m) => m * magnitude).find((s) => s >= raw) ?? magnitude * 10
  const top = Math.max(step, Math.ceil(maxTotal.value / step) * step)
  const values: number[] = []
  for (let v = 0; v <= top; v += step) values.push(v)
  return { values, top }
})

const slot = computed(() => plotWidth / Math.max(props.days.length, 1))
const barWidth = computed(() => Math.min(44, slot.value * 0.56))

function y(value: number) {
  return PAD.top + plotHeight - (value / ticks.value.top) * plotHeight
}

const bars = computed(() =>
  props.days.map((day, index) => {
    const x = PAD.left + index * slot.value + (slot.value - barWidth.value) / 2
    let base = 0
    const segments = SERIES.map((series) => {
      const value = day[series.key]
      const bottom = y(base)
      base += value
      const top = y(base)
      return { ...series, value, x, y: top, height: Math.max(0, bottom - top) }
    }).filter((s) => s.value > 0)
    const visible = segments.map((s, i) => ({
      ...s,
      height: i < segments.length - 1 ? Math.max(0, s.height - GAP) : s.height,
      y: s.y,
      top: i === segments.length - 1
    }))
    return { day, index, x, total: base, segments: visible }
  })
)

function segmentPath(x: number, top: number, width: number, height: number, rounded: boolean) {
  const r = rounded ? Math.min(4, height, width / 2) : 0
  const bottom = top + height
  return `M${x},${bottom} V${top + r} Q${x},${top} ${x + r},${top} H${x + width - r} Q${x + width},${top} ${x + width},${top + r} V${bottom} Z`
}

const tooltip = computed(() => (hovered.value === null ? null : bars.value[hovered.value]))
</script>

<template>
  <div>
    <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
      <ul class="flex flex-wrap gap-4 text-xs text-slate-600">
        <li v-for="series in SERIES" :key="series.key" class="flex items-center gap-1.5">
          <span class="h-2.5 w-2.5 rounded-sm" :style="{ background: series.color }" aria-hidden="true" />
          {{ series.label }}
        </li>
      </ul>
      <button class="text-xs font-medium text-brand-700 hover:underline" @click="showTable = !showTable">
        {{ showTable ? 'Grafiği göster' : 'Tablo olarak göster' }}
      </button>
    </div>

    <div v-if="!showTable" class="relative">
      <svg :viewBox="`0 0 ${WIDTH} ${HEIGHT}`" class="h-auto w-full" role="img" aria-label="Son 7 günün teslim durumu">
        <g>
          <template v-for="tick in ticks.values" :key="tick">
            <line :x1="PAD.left" :x2="WIDTH - PAD.right" :y1="y(tick)" :y2="y(tick)" :stroke="tick === 0 ? '#c2c2c2' : '#e7e7e7'" stroke-width="1" />
            <text :x="PAD.left - 8" :y="y(tick)" dy="0.32em" text-anchor="end" class="fill-slate-400 text-[11px] tabular-nums">{{ formatNumber(tick) }}</text>
          </template>
        </g>
        <g v-for="bar in bars" :key="bar.day.day">
          <path
            v-for="segment in bar.segments"
            :key="segment.key"
            :d="segmentPath(segment.x, segment.y, barWidth, segment.height, segment.top)"
            :fill="segment.color"
            :opacity="hovered === null || hovered === bar.index ? 1 : 0.45"
          />
          <text :x="bar.x + barWidth / 2" :y="HEIGHT - 8" text-anchor="middle" class="fill-slate-500 text-[11px]">{{ formatDay(bar.day.day) }}</text>
          <rect
            :x="PAD.left + bar.index * slot"
            :y="PAD.top"
            :width="slot"
            :height="plotHeight"
            fill="transparent"
            @mouseenter="hovered = bar.index"
            @mouseleave="hovered = null"
          />
        </g>
      </svg>
      <div
        v-if="tooltip"
        class="pointer-events-none absolute top-2 z-10 w-44 rounded-lg bg-white p-3 text-xs shadow-lg ring-1 ring-slate-200"
        :style="{ left: `min(calc(${((tooltip.x + barWidth / 2) / WIDTH) * 100}% + 12px), calc(100% - 11rem))` }"
      >
        <p class="mb-1.5 font-semibold text-slate-900">{{ formatDay(tooltip.day.day) }}</p>
        <p v-for="series in SERIES" :key="series.key" class="flex items-center justify-between gap-2 py-0.5 text-slate-600">
          <span class="flex items-center gap-1.5"><span class="h-2 w-2 rounded-sm" :style="{ background: series.color }" />{{ series.label }}</span>
          <span class="font-medium tabular-nums text-slate-900">{{ formatNumber(tooltip.day[series.key]) }}</span>
        </p>
      </div>
    </div>

    <table v-else class="mf-table">
      <thead>
        <tr>
          <th>Gün</th>
          <th v-for="series in SERIES" :key="series.key" class="text-right">{{ series.label }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="day in days" :key="day.day">
          <td>{{ formatDay(day.day) }}</td>
          <td v-for="series in SERIES" :key="series.key" class="text-right tabular-nums">{{ formatNumber(day[series.key]) }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
