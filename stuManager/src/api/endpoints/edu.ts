/**
 * 教学组织（学院 / 专业 / 班级）公共下拉接口。
 *
 * 【口径】`/edu/college/options` 与 `/edu/class/options` 只需登录（第 29 课整改后开放），
 * 学生、辅导员、书记、院长都能取到，用于筛选与表单下拉；
 * 而列表/编辑等管理接口仍各自要求 `system:college:list` / `system:class:list` 等权限点。
 */
import { http } from '../http'

/** 学院下拉项（EduCollegeVO 裁剪）。 */
export interface CollegeOption {
  id: number
  collegeCode: string
  collegeName: string
  status: number
}

/** 班级下拉项（EduClassVO 裁剪）。 */
export interface ClassOption {
  id: number
  className: string
  grade: string
  collegeName: string | null
}

/** 学院下拉：GET /edu/college/options */
export function fetchCollegeOptions(): Promise<CollegeOption[]> {
  return http.get<CollegeOption[]>('/edu/college/options', { silent: true })
}

/** 班级下拉：GET /edu/class/options */
export function fetchClassOptions(): Promise<ClassOption[]> {
  return http.get<ClassOption[]>('/edu/class/options', { silent: true })
}
