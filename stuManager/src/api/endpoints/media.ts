/**
 * 媒体宣传接口（学院宣传统计，第 48 课）。
 *
 * 作品 = 学院对外发布的文章/视频登记（平台/级别/发布日/阅读点赞等计数/考核分值）；
 * 平台 = 字典表 media_platform（可增删改停用，被作品引用时禁止删除）。
 * 数据范围由后端强制：admin 全量，书记/院长/辅导员=本院；学生无此模块。
 */
import { http } from '../http'
import type { PageResult } from '../types'

// ---------------------------------------------------------------------------
// VO
// ---------------------------------------------------------------------------

/** 宣传作品列表/详情项（MediaArticleVO）。 */
export interface MediaArticleVO {
  id: number
  platformId: number
  /** 登记时的平台名快照 */
  platformName: string | null
  collegeId: number | null
  collegeName: string | null
  title: string
  level: string | null
  /** yyyy-MM-dd */
  publishTime: string | null
  url: string | null
  author: string | null
  content: string | null
  coverImage: string | null
  readCount: number | null
  likeCount: number | null
  watchCount: number | null
  commentCount: number | null
  score: number | null
  remark: string | null
  creatorName: string | null
  createTime: string | null
}

/** 平台字典项（MediaPlatform 实体）。 */
export interface MediaPlatformVO {
  id: number
  name: string
  sortOrder: number | null
  /** 1 启用 0 停用 */
  status: number
  createTime: string | null
  updateTime: string | null
}

/** 按平台统计行（/media/article/statistics → byPlatform）。 */
export interface MediaStatsByPlatform {
  platformId: number
  platformName: string
  articleCount: number
  readTotal: number
  likeTotal: number
  scoreTotal: number
}

/** 按级别统计行（/media/article/statistics → byLevel）。 */
export interface MediaStatsByLevel {
  level: string
  articleCount: number
  readTotal: number
  scoreTotal: number
}

/** 统计汇总（统计范围同作品分页口径，由后端按登录人学院收口）。 */
export interface MediaStatsVO {
  byPlatform: MediaStatsByPlatform[]
  byLevel: MediaStatsByLevel[]
}

// ---------------------------------------------------------------------------
// 入参
// ---------------------------------------------------------------------------

export interface MediaArticleQuery {
  platformId?: number
  level?: string
  /** 标题/作者模糊 */
  keyword?: string
  /** yyyy-MM-dd */
  startDate?: string
  /** yyyy-MM-dd */
  endDate?: string
  pageNum?: number
  pageSize?: number
}

/** 登记作品：platformId/title/publishTime 必填，计数可空默认 0。 */
export interface MediaArticleSave {
  platformId: number
  title: string
  level?: string | null
  /** yyyy-MM-dd */
  publishTime: string
  url?: string | null
  author?: string | null
  content?: string | null
  coverImage?: string | null
  readCount?: number | null
  likeCount?: number | null
  watchCount?: number | null
  commentCount?: number | null
  score?: number | null
  remark?: string | null
}

/** 编辑作品：字段可空 = 不修改（后端口径）。 */
export type MediaArticleUpdate = Partial<MediaArticleSave>

export interface MediaPlatformQuery {
  name?: string
  status?: number
  pageNum?: number
  pageSize?: number
}

export interface MediaPlatformCreate {
  name: string
  sortOrder?: number | null
}

export interface MediaPlatformUpdate {
  name: string
  sortOrder?: number | null
  /** 1 启用 0 停用（编辑时必填） */
  status: number
}

// ---------------------------------------------------------------------------
// 接口
// ---------------------------------------------------------------------------

/** 分页查作品（发布日倒序，含平台名/学院名/登记人）。 */
export function pageArticles(query: MediaArticleQuery = {}): Promise<PageResult<MediaArticleVO>> {
  return http.get<PageResult<MediaArticleVO>>('/media/article/page', {
    params: { ...query },
    silent: true,
  })
}

/** 查作品详情。 */
export function fetchArticle(id: number): Promise<MediaArticleVO> {
  return http.get<MediaArticleVO>(`/media/article/${id}`, { silent: true })
}

/** 登记作品，返回新 ID。 */
export function createArticle(data: MediaArticleSave): Promise<number> {
  return http.post<number>('/media/article', { data })
}

/** 编辑作品（null 字段=不修改）。 */
export function updateArticle(id: number, data: MediaArticleUpdate): Promise<null> {
  return http.put<null>(`/media/article/${id}`, { data })
}

/** 删除作品（软删，进回收站）。 */
export function deleteArticle(id: number): Promise<null> {
  return http.del<null>(`/media/article/${id}`)
}

/** 统计汇总：按平台 + 按级别。 */
export function articleStatistics(): Promise<MediaStatsVO> {
  return http.get<MediaStatsVO>('/media/article/statistics', { silent: true })
}

/** 启用平台列表（作品登记下拉数据源，仅需登录）。 */
export function listPlatforms(): Promise<MediaPlatformVO[]> {
  return http.get<MediaPlatformVO[]>('/media/platform/list', { silent: true })
}

/** 分页查平台（含停用，sort_order 升序）。 */
export function pagePlatforms(query: MediaPlatformQuery = {}): Promise<PageResult<MediaPlatformVO>> {
  return http.get<PageResult<MediaPlatformVO>>('/media/platform/page', {
    params: { ...query },
    silent: true,
  })
}

/** 新增平台（名称全局唯一）。 */
export function createPlatform(data: MediaPlatformCreate): Promise<number> {
  return http.post<number>('/media/platform', { data })
}

/** 编辑平台（status 必填 0/1）。 */
export function updatePlatform(id: number, data: MediaPlatformUpdate): Promise<null> {
  return http.put<null>(`/media/platform/${id}`, { data })
}

/** 删除平台：平台下仍有作品时后端 400（请改停用）。 */
export function deletePlatform(id: number): Promise<null> {
  return http.del<null>(`/media/platform/${id}`)
}
