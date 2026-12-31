import { MAX_PAGE_SIZE, type PageResult } from './types'

/** 需要完整集合的授权视图逐页读取，沿用接口的单页上限。 */
export async function readPages<T>(fetchPage: (page: number, size: number) => Promise<PageResult<T>>): Promise<T[]> {
  const result: T[] = []
  for (let page = 1; ; page++) {
    const { records, total } = await fetchPage(page, MAX_PAGE_SIZE)
    result.push(...records)
    if (result.length >= total || records.length < MAX_PAGE_SIZE) return result
  }
}
