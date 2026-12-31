import { onScopeDispose, ref, shallowRef } from 'vue'

import type { PageResult } from '@/api/types'

export function usePagedList<T>(fetchPage: (pageNum: number, pageSize: number) => Promise<PageResult<T>>) {
  const rows = shallowRef<T[]>([])
  const total = ref(0)
  const pageNum = ref(1)
  const pageSize = ref(10)
  const loading = ref(false)
  const settled = ref(false)
  const error = shallowRef<unknown>(null)
  let sequence = 0

  onScopeDispose(() => { sequence++ })

  async function load(): Promise<void> {
    const request = ++sequence
    error.value = null
    loading.value = true
    try {
      const page = await fetchPage(pageNum.value, pageSize.value)
      if (request !== sequence) return
      const last = Math.max(1, Math.ceil(page.total / pageSize.value))
      if (pageNum.value > last) {
        pageNum.value = last
        await load()
        return
      }
      rows.value = page.records
      total.value = page.total
      settled.value = true
    } catch (cause) {
      if (request === sequence) error.value = cause
    } finally {
      if (request === sequence) loading.value = false
    }
  }

  function search(): void {
    pageNum.value = 1
    void load()
  }

  function go(page: number): void {
    if (page === pageNum.value) return
    pageNum.value = page
    void load()
  }

  function resize(size: number): void {
    pageSize.value = size
    search()
  }

  return { rows, total, pageNum, pageSize, loading, settled, error, load, search, go, resize }
}
