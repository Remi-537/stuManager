import { API_BASE_URL, REQUEST_TIMEOUT } from '../config'

export interface ApiEnvelope<T> {
  code: number
  msg: string
  data: T
}

interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: Record<string, unknown>
  timeout?: number
}

/** 统一请求：按后端 Result.code 判成败，成功直接返回 data。 */
export function request<T>(options: RequestOptions): Promise<T> {
  return new Promise((resolve, reject) => {
    wx.request({
      url: `${API_BASE_URL}${options.url}`,
      method: options.method || 'GET',
      data: options.data,
      timeout: options.timeout || REQUEST_TIMEOUT,
      header: { 'Content-Type': 'application/json' },
      success: (res) => {
        const body = res.data as ApiEnvelope<T> | undefined
        if (res.statusCode < 200 || res.statusCode >= 300) {
          reject(new Error(body && body.msg ? body.msg : `网络请求失败（HTTP ${res.statusCode}）`))
          return
        }
        if (!body || typeof body.code !== 'number') {
          reject(new Error('服务返回格式异常，请稍后重试'))
          return
        }
        if (body.code !== 200) {
          reject(new Error(body.msg || '请求失败'))
          return
        }
        resolve(body.data)
      },
      fail: (err) => {
        reject(new Error(err.errMsg || '网络异常，请稍后重试'))
      },
    })
  })
}
