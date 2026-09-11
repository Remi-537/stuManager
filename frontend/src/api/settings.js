import http from './http'

/**
 * 系统设置相关接口（数据字典 / 参数配置 / 操作日志）。
 * 字典下拉 options 在 api/dict.js（getDictOptions），这里只放管理端的 CRUD。
 * 权限点：字典 system:dict:add/update/delete；参数 system:config:add/update/delete；日志 system:operlog:list。
 */

// ===== 字典类型 =====
export const dictTypePage = (params) => http.get('/system/dict/type/page', { params })
export const dictTypeCreate = (data) => http.post('/system/dict/type', data)
export const dictTypeUpdate = (id, data) => http.put(`/system/dict/type/${id}`, data)
export const dictTypeDelete = (id) => http.delete(`/system/dict/type/${id}`)

// ===== 字典项 =====
export const dictDataPage = (params) => http.get('/system/dict/data/page', { params })
export const dictDataCreate = (data) => http.post('/system/dict/data', data)
export const dictDataUpdate = (id, data) => http.put(`/system/dict/data/${id}`, data)
export const dictDataDelete = (id) => http.delete(`/system/dict/data/${id}`)

// ===== 参数配置 =====
export const configPage = (params) => http.get('/system/config/page', { params })
export const configCreate = (data) => http.post('/system/config', data)
export const configUpdate = (id, data) => http.put(`/system/config/${id}`, data)
export const configDelete = (id) => http.delete(`/system/config/${id}`)

// ===== 操作日志（只读）=====
export const operLogPage = (params) => http.get('/system/operlog/page', { params })
