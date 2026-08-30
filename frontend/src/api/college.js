import http from './http'

/** 分页查询学院（专业页的"所属学院"下拉数据用） */
export const pageColleges = (params) => http.get('/edu/college/page', { params })
