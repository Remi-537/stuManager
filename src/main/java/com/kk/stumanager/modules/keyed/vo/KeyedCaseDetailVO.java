package com.kk.stumanager.modules.keyed.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 重点关注详情响应模型
 *
 * 用于 GET /keyed/{id}。在列表字段基础上追加跟踪记录时间线。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class KeyedCaseDetailVO extends KeyedCaseVO {

    /** 跟踪帮扶记录时间线（按帮扶时间正序）；无记录时为空数组 */
    /** 业务字段：records */
    private List<KeyedRecordVO> records;

    /** 建档附件（按上传顺序）；无附件时为空数组 */
    private List<KeyedAttachmentVO> attachments;
}
