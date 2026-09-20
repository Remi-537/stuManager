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
