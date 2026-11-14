/** 后端基础地址。dev = /api-dev（Vite 代理），prod = /api。禁止业务代码硬编码。 */
export const API_BASE: string = import.meta.env.VITE_API_BASE ?? '/api-dev'
