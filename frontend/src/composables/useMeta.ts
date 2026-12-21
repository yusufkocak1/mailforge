import { ref } from 'vue'
import { metaApi } from '@/api/endpoints'
import type { Meta } from '@/api/types'

const meta = ref<Meta | null>(null)
let loading: Promise<Meta> | null = null

export function useMeta() {
  async function load(): Promise<Meta> {
    if (meta.value) return meta.value
    loading ??= metaApi.get().then((value) => (meta.value = value))
    return loading
  }
  return { meta, load }
}
