package com.kk.stumanager.modules.disc.vo;

import com.kk.stumanager.modules.disc.entity.DiscCase;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 违纪事件响应模型
 *
 * 对应接口：GET /disc/case/page。
 *
 * 学生姓名/班级名/登记人姓名/处分决定信息为联表带出的字段，直接由查询返回；
 * discLevelText/decisionStatusText 为后端翻译好的文案（编码入库、文案出库）。
 */
@Data
public class DiscCaseVO {

    /** 违纪事件ID（主键） */
    /** 记录ID */
    private Long id;
    /** 违纪学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名（联表带出，未关联时为 null） */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称（联表带出，未关联时为 null） */
    /** 班级名称 */
    private String className;

    /** 违纪发生时间（ISO-8601） */
    /** 业务字段：occurTime */
    private LocalDateTime occurTime;
    /** 违纪地点（可空，≤100 字符） */
    /** 业务字段：location */
    private String location;
    /** 违纪事实描述（≤1000 字符） */
    /** 业务字段：description */
    private String description;
    /** 登记人ID */
    /** 业务字段：reporterId */
    private Long reporterId;

    /** 登记人姓名（联表带出，未关联时为 null） */
    /** 业务字段：reporterName */
    private String reporterName;

    /** 违纪事件状态（0待处理 1已处分） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
    /** 违纪事件状态文案（待处理/已处分） */
    /** 状态文案 */
    private String statusText;
    /** 创建时间（ISO-8601） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    // ===== 处分决定信息（联表带出，未处分时全为 null）=====

    /** 处分决定ID（联表带出，未处分时为 null） */
    /** 业务字段：decisionId */
    private Long decisionId;

    /** 处分决定文号（联表带出，未处分时为 null，如 校学字〔2026〕12号） */
    /** 业务字段：decisionNo */
    private String decisionNo;

    /** 处分级别码（0无 1警告 2严重警告 3记过 4留校察看 5开除学籍；联表带出，未处分时为 null） */
    /** 业务字段：discLevel */
    private Integer discLevel;

    /** 处分级别文案（如 记过；discLevel 为 null 时为 null） */
    /** 业务字段：discLevelText */
    private String discLevelText;

    /** 处分决定状态码（0决定中 1已生效 2已解除；联表带出，未处分时为 null） */
    /** 业务字段：decisionStatus */
    private Integer decisionStatus;

    /** 处分决定状态文案（如 已生效；decisionStatus 为 null 时为 null） */
    /** 业务字段：decisionStatusText */
    private String decisionStatusText;

    /** 实体 -> VO 基础字段拷贝（联表字段与文案字段需另行填充）。 */
    public static DiscCaseVO from(DiscCase discCase) {
        DiscCaseVO vo = new DiscCaseVO();
        BeanUtils.copyProperties(discCase, vo);
        return vo;
    }
}
