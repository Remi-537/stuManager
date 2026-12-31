/**
 * 系统参数读取（只读）。
 *
 * 【为什么前端要读参数】请假流程图需要判断"请假天数是否超过阈值"，才能如实标注
 * 二级审批（学工书记）环节是"已进入"还是"未超阈值、未进入"。
 * 阈值由 `leave.maxDays` 决定，硬编码 3 天会在管理员改配置后变成假信息。
 *
 * 契约（源码实测）：`GET /system/config/value/{configKey}` 只有 `@SaCheckLogin`——
 * **登录即可读**，不需要 system:config:list（那是分页/详情接口的权限点）。
 * 参数不存在时返回 code=404。
 */
import { http } from '../http'
import type { PageQuery, PageResult } from '../types'

/** 系统参数（SysConfigVO 裁剪）。 */
export interface SystemConfigVO {
  id: number
  configKey: string
  configValue: string
  remark: string | null
  createTime: string | null
}

/** 按 key 读取参数值；失败返回 null（调用方降级为"阈值未知"，不打断主流程）。 */
export async function fetchConfigValue(configKey: string): Promise<string | null> {
  try {
    const config = await http.get<SystemConfigVO>(`/system/config/value/${configKey}`, { silent: true })
    return config?.configValue ?? null
  } catch {
    return null
  }
}

/** 按 key 读取完整参数（含 id —— 更新接口按 id 走，前端需要它才能保存）。 */
export async function fetchConfig(configKey: string): Promise<SystemConfigVO | null> {
  try {
    return await http.get<SystemConfigVO>(`/system/config/value/${configKey}`, { silent: true })
  } catch {
    return null
  }
}

/** 更新参数值：PUT /system/config/{id}（需 system:config:update；configKey 只做校验、不参与更新）。 */
export function updateConfig(
  id: number,
  data: { configKey: string; configValue: string; remark?: string },
): Promise<null> {
  return http.put<null>(`/system/config/${id}`, { data })
}

export function fetchConfigPage(query: PageQuery & { keyword?: string }): Promise<PageResult<SystemConfigVO>> {
  return http.get('/system/config/page', { params: { ...query }, silent: true })
}

export function createConfig(data: { configKey: string; configValue: string; remark?: string }): Promise<number> {
  return http.post('/system/config', { data })
}

export function removeConfig(id: number): Promise<null> {
  return http.del(`/system/config/${id}`)
}
