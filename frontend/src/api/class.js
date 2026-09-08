import http from './http'

/** 分页查询班级（支持 keyword/collegeId/majorId/grade/pageNum/pageSize） */
export const pageClasses = (params) => http.get('/edu/class/page', { params })

/** 班级下拉选项（登录即可；业务页筛选/表单用，避免因缺系统权限报错） */
export const classOptions = () => http.get('/edu/class/options')

/** 班级详情（含学院名+专业名） */
export const getClass = (id) => http.get(`/edu/class/${id}`)

/** 新增班级 */
export const createClass = (data) => http.post('/edu/class', data)

/** 修改班级（classCode 不可改） */
export const updateClass = (id, data) => http.put(`/edu/class/${id}`, data)

/** 软删除 */
export const deleteClass = (id) => http.delete(`/edu/class/${id}`)

/** 彻底删除（物理删除，无需先软删；不可恢复） */
export const hardDeleteClass = (id) => http.delete(`/edu/class/${id}/hard`)
