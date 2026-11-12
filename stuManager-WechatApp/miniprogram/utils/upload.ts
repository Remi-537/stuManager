import { API_BASE_URL, UPLOAD_TIMEOUT } from '../config'
import type { ApiEnvelope } from './request'

export interface UploadedFile {
  name: string
  url: string
  size: number
}

/** 上传单个附件到晚归登记公开上传接口。 */
export function uploadLateReturnFile(filePath: string): Promise<UploadedFile> {
  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: `${API_BASE_URL}/apartment/late-return/upload`,
      filePath,
      name: 'file',
      timeout: UPLOAD_TIMEOUT,
      success: (res) => {
        let body: ApiEnvelope<UploadedFile> | undefined
        try {
          body = JSON.parse(res.data) as ApiEnvelope<UploadedFile>
        } catch {
          reject(new Error('上传响应解析失败，请重试'))
          return
        }
        if (res.statusCode < 200 || res.statusCode >= 300) {
          reject(new Error(body && body.msg ? body.msg : `上传失败（HTTP ${res.statusCode}）`))
          return
        }
        if (!body || body.code !== 200 || !body.data) {
          reject(new Error(body && body.msg ? body.msg : '上传失败，请重试'))
          return
        }
        resolve(body.data)
      },
      fail: (err) => {
        reject(new Error(err.errMsg || '上传失败，请检查网络后重试'))
      },
    })
  })
}
