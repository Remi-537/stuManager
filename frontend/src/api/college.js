import http from './http'

/** 分页查询学院（支持 keyword/pageNum/pageSize） */
export const pageColleges = (params) => http.get('/edu/college/page', { params })

/** 学院下拉选项（登录即可；业务页筛选/表单用，避免因缺系统权限报错） */
export const collegeOptions = () => http.get('/edu/college/options')

/** 学院详情 */
export const getCollege = (id) => http.get(`/edu/college/${id}`)

/** 新增学院 */
export const createCollege = (data) => http.post('/edu/college', data)

/** 修改学院（collegeCode 不可改） */
export const updateCollege = (id, data) => http.put(`/edu/college/${id}`, data)

/** 软删除（学院下存在专业时后端会拒绝） */
export const deleteCollege = (id) => http.delete(`/edu/college/${id}`)

/** 彻底删除（物理删除，无需先软删；不可恢复） */
export const hardDeleteCollege = (id) => http.delete(`/edu/college/${id}/hard`)
