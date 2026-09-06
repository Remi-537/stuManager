import http from './http'

/**
 * 字典下拉选项（后端 GET /system/dict/data/options/{dictCode}，@SaCheckLogin 全员可用）。
 * 返回 [{dictLabel, dictValue}, ...]，前端下拉用 label=dictLabel、value=dictValue。
 */
export const getDictOptions = (dictCode) => http.get(`/system/dict/data/options/${dictCode}`)
