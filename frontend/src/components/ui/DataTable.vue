<script setup lang="ts" generic="T extends { id: number | string }">
export interface Column {
  key: string
  label: string
  align?: 'left' | 'right'
  class?: string
}

defineProps<{ columns: Column[]; rows: T[]; loading?: boolean }>()
</script>

<template>
  <div class="overflow-x-auto">
    <table class="mf-table">
      <thead class="bg-slate-50/70">
        <tr>
          <th v-for="column in columns" :key="column.key" :class="[column.align === 'right' ? 'text-right' : '', column.class]" scope="col">
            {{ column.label }}
          </th>
        </tr>
      </thead>
      <tbody class="divide-y divide-slate-100 bg-white">
        <tr v-if="loading">
          <td :colspan="columns.length" class="py-10 text-center text-slate-400">Yükleniyor…</td>
        </tr>
        <template v-else>
          <tr v-for="row in rows" :key="row.id">
            <td v-for="column in columns" :key="column.key" :class="[column.align === 'right' ? 'text-right' : '', column.class]">
              <slot :name="`cell-${column.key}`" :row="row">{{ (row as Record<string, unknown>)[column.key] }}</slot>
            </td>
          </tr>
        </template>
      </tbody>
    </table>
    <slot v-if="!loading && rows.length === 0" name="empty" />
  </div>
</template>
