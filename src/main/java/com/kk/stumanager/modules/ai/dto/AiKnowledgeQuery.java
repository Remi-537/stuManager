package com.kk.stumanager.modules.ai.dto;

import lombok.Data;

/**
 * 知识库列表查询参数（分页口径与全项目一致：pageNum 从 1 开始，pageSize 上限 100）。
 */
@Data
public class AiKnowledgeQuery {

    private String keyword;

    /** 0待处理 1解析中 2已入库 3失败；空 = 全部 */
    private Integer status;

    private Integer pageNum;

    private Integer pageSize;

    /** 由 Service 计算，禁止前端传入 */
    private Long offset;
}
