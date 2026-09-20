/**
 * 文件上传。
 *
 * 契约（docs/16 实测）：`POST /file/upload`，form-data 字段名 `file`，登录即可（学生也能传自己的材料）。
 * 返回 `{ url, name, size }`；local 模式下 url 形如 `/api-dev/file/view/2026/09/xxx.png`，
 * **必须原样回传入库**（后端 PartyServiceImpl 按前缀白名单校验），前端不得改写。
 *
 * 后端限制：扩展名白名单（图片）+ 大小上限（application.yml multipart 10MB）。
 */
import { http } from '../http'
import type { FileUploadVO } from '../types'

/** 上传一个文件，返回可直接渲染的地址。超时放宽到 60s（大图 + 慢网络）。 */
export function uploadFile(file: File): Promise<FileUploadVO> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<FileUploadVO>('/file/upload', { formData, timeoutMs: 60_000 })
}
