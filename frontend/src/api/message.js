import http from './http'

/**
 * 站内消息 API（登录即可用；数据恒为本人，后端从登录态推导）。
 */

/** 我的消息分页（read：0未读 / 1已读 / 不传=全部） */
export const pageMyMessages = (params) => http.get('/system/message/my/page', { params })

/** 我的未读消息数（顶栏铃铛角标） */
export const getUnreadCount = () => http.get('/system/message/unread-count')

/** 单条标为已读 */
export const markMessageRead = (id) => http.put(`/system/message/${id}/read`)

/** 全部标为已读 */
export const markAllMessagesRead = () => http.put('/system/message/read-all')
