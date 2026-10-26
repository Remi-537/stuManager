package com.kk.stumanager.modules.aid.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 困难认定申请响应模型
 *
 * 对应接口：GET /aid/difficulty/page（困难认定分页，dean/书记本院、辅导员本班、学生本人可见）。
 */
@Data
public class AidDifficultyApplyVO {

    /** 困难认定申请 ID */
    /** 记录ID */
    private Long id;
    /** 学生档案 ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名（联表带出，未关联时为 null） */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称（联表带出，未关联时为 null） */
    /** 班级名称 */
    private String className;

    /** 申请理由（家庭情况说明，≤1000 字符） */
    /** 失败原因 */
    private String reason;

    /** 学生上传的证明材料（null=无附件） */
    private List<AidAttachmentVO> attachments;

    /** 认定结果等级编码（申请时为 null，认定通过后回填；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难） */
    /** 业务字段：level */
    private String level;

    /** 认定等级文案（如 特别困难；level 为 null 时保持 null） */
    /** 业务字段：levelText */
    private String levelText;

    /** 困难认定状态（0待评议 1待学院审核 2已认定 3未通过） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 认定状态文案（如 待评议） */
    /** 状态文案 */
    private String statusText;

    /** 审核意见（可空，评审时回填，≤500 字符） */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
