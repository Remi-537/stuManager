import http from './http'

/** 登录：成功返回用户信息（角色+权限），登录态由浏览器 Cookie 自动携带（不返回 token） */
export const login = (data) => http.post('/auth/login', data)

/** 注册：返回新用户 ID */
export const register = (data) => http.post('/auth/register', data)

/** 注销 */
export const logout = () => http.post('/auth/logout')

/** 当前登录用户信息（含角色） */
export const me = () => http.get('/auth/me')
