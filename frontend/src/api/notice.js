import http from './http'

/**
 * 公告通知 API（第 44 课⑥）。
 * 权限点：notice:list（全员可读）、notice:manage（院长/书记/admin 可发）。
 */
export const pageNotices = (params) => http.get('/notice/page', { params })
export const noticeDetail = (id) => http.get(`/notice/${id}`)
export const createNotice = (data) => http.post('/notice', data)
export const updateNotice = (id, data) => http.put(`/notice/${id}`, data)
export const publishNotice = (id) => http.put(`/notice/${id}/publish`)
export const revokeNotice = (id) => http.put(`/notice/${id}/revoke`)
export const deleteNotice = (id) => http.delete(`/notice/${id}`)
