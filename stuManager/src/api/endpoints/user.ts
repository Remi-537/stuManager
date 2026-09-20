/**
 * 用户下拉（系统管理）。
 *
 * `GET /system/user/options` 只需登录，且按登录人数据范围收口
 * （admin 全量 / 院长·书记本院 / 辅导员本班学生 / 学生仅本人）——
 * 因此党员管理建档时"选教师账号"可以直接用它，不需要 system:user:list 权限。
 */
import { http } from '../http'

/** 用户下拉项（SysUserVO 裁剪）。 */
export interface UserOption {
  id: number
  username: string
  realName: string | null
  userNo: string | null
  userType: number | null
  collegeId: number | null
}

/**
 * 用户下拉：GET /system/user/options?userType=1
 *
 * @param userType 1 教师/管理岗，2 学生；不传默认查教师（与后端一致）
 */
export function fetchUserOptions(userType?: number): Promise<UserOption[]> {
  return http.get<UserOption[]>('/system/user/options', { params: { userType }, silent: true })
}
