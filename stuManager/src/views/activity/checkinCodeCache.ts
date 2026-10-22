import type { CheckinCodeVO } from '@/api/endpoints/activity'

interface CachedCheckinCode {
  purpose: 1 | 2
  code: CheckinCodeVO
}

// 模块级缓存：弹窗卸载/路由切换后仍保留最近一次生成的码，回到详情可继续展示
const cache = new Map<number, CachedCheckinCode>()

export function readCachedCheckinCode(activityId: number): CachedCheckinCode | null {
  return cache.get(activityId) ?? null
}

export function writeCachedCheckinCode(activityId: number, purpose: 1 | 2, code: CheckinCodeVO): void {
  cache.set(activityId, { purpose, code })
}

export function clearCachedCheckinCode(activityId: number): void {
  cache.delete(activityId)
}
