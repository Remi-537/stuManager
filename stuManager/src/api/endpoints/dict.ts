/**
 * 数据字典公共接口。
 *
 * 【为什么单独一个文件】请假类型、性别、处分等级等都要用字典下拉，
 * 若每个业务模块各写一份，口径会漂移。这里做唯一出口，后续模块直接复用。
 *
 * 契约（实测）：GET /system/dict/data/options/{dictCode}
 *   - 只需登录（无 @SaCheckPermission），学生也能取到；
 *   - 只返回 status=0（启用）的数据，后端已按 sort 升序；
 *   - 展示文案一律取 dictLabel —— 前端**禁止**自建编码到中文的映射（编码入库、文案出库）。
 */
import { http } from '../http'
import type { PageQuery, PageResult } from '../types'

/** 字典数据项（SysDictDataVO）。 */
export interface DictOption {
  id: number
  dictCode: string
  dictLabel: string
  dictValue: string
  sort: number | null
  status: number | null
  remark: string | null
  createTime: string | null
}

/**
 * 取某字典编码下的启用项。
 *
 * silent：由调用方内联展示错误（下拉拉取失败时页面给出明确提示，而不是弹一条转瞬即逝的 Toast）。
 */
export function fetchDictOptions(dictCode: string): Promise<DictOption[]> {
  return http.get<DictOption[]>(`/system/dict/data/options/${dictCode}`, { silent: true })
}

export interface DictType {
  id: number
  dictCode: string
  dictName: string
  status: number | null
  remark: string | null
}

export function fetchDictTypePage(query: PageQuery & { keyword?: string }): Promise<PageResult<DictType>> {
  return http.get('/system/dict/type/page', { params: { ...query }, silent: true })
}

export function fetchDictDataPage(query: PageQuery & { dictCode: string }): Promise<PageResult<DictOption>> {
  return http.get('/system/dict/data/page', { params: { ...query }, silent: true })
}

export function saveDictType(data: Omit<DictType, 'id'>, id?: number): Promise<unknown> {
  return id === undefined
    ? http.post('/system/dict/type', { data })
    : http.put(`/system/dict/type/${id}`, { data })
}

export function saveDictItem(data: Omit<DictOption, 'id' | 'createTime'>, id?: number): Promise<unknown> {
  return id === undefined
    ? http.post('/system/dict/data', { data })
    : http.put(`/system/dict/data/${id}`, { data })
}

export function removeDictType(id: number): Promise<null> {
  return http.del(`/system/dict/type/${id}`)
}

export function removeDictItem(id: number): Promise<null> {
  return http.del(`/system/dict/data/${id}`)
}
