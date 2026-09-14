import http from './http'

/**
 * 学院宣传统计 API（第 48 课重构版）。
 * 平台=字典表动态维护（media:platform:*），作品=院级登记（media:article:*）。
 * 旧"学生媒体账号"接口（/media/page、/media/my/page）已随后端模块下线。
 */

// —— 平台字典 ——
export const listPlatforms = () => http.get('/media/platform/list')
export const pagePlatforms = (params) => http.get('/media/platform/page', { params })
export const createPlatform = (data) => http.post('/media/platform', data)
export const updatePlatform = (id, data) => http.put(`/media/platform/${id}`, data)
export const deletePlatform = (id) => http.delete(`/media/platform/${id}`)

// —— 宣传作品 ——
export const pageArticles = (params) => http.get('/media/article/page', { params })
export const articleDetail = (id) => http.get(`/media/article/${id}`)
export const createArticle = (data) => http.post('/media/article', data)
export const updateArticle = (id, data) => http.put(`/media/article/${id}`, data)
export const deleteArticle = (id) => http.delete(`/media/article/${id}`)
export const articleStatistics = () => http.get('/media/article/statistics')
