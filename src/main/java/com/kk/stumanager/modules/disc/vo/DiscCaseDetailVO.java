package com.kk.stumanager.modules.disc.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.List;

/**
 * 违纪事件详情响应模型（第 44 课）
 *
 * 对应接口：GET /disc/case/{id}/detail。
 *
 * 在列表 VO（事件 + 最新决定摘要/文案）基础上追加：决定完整字段（日期/期限）
 * + 该事件全部申诉记录 + 全部解除申请记录，前端"查看详情"弹窗一次请求拿全。
 * 各 statusText/文案字段仍由后端翻译（编码入库、文案出库）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DiscCaseDetailVO extends DiscCaseVO {

    /** 处分决定日期（取最新决定；无决定时为 null） */
    /** 业务字段：decisionDate */
    private LocalDate decisionDate;

    /** 处分期限（月）（取最新决定；开除学籍无期限=NULL） */
    /** 业务字段：validPeriod */
    private Integer validPeriod;

    /** 该事件的全部申诉记录（最新在前）；无申诉时为空数组 */
    /** 业务字段：appeals */
    private List<DiscAppealVO> appeals;

    /** 该事件的全部解除申请记录（最新在前）；无申请时为空数组 */
    /** 业务字段：removes */
    private List<DiscRemoveVO> removes;
}
