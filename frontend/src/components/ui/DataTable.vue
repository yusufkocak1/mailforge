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
  <div class="table-card">
    <table class="table">
      <thead>
        <tr>
          <th v-for="column in columns" :key="column.key" :class="[column.align === 'right' ? 'text-right' : 'text-left', column.class]" scope="col">
            {{ column.label }}
          </th>
        </tr>
      </thead>
      <tbody>
        <template v-if="loading">
          <tr v-for="n in 3" :key="n">
            <td :colspan="columns.length"><div class="skeleton h-5 w-full" /></td>
          </tr>
        </template>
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
