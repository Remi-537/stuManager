package com.kk.stumanager.modules.aid.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 资助申请响应模型
 *
 * 对应接口：GET /aid/apply/page（资助申请分页，dean/书记本院、辅导员本班、学生本人可见）。
 */
@Data
public class AidApplicationVO {

    /** 资助申请 ID */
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

    /** 资助项目 ID */
    /** 业务字段：fundItemId */
    private Long fundItemId;

    /** 项目名称（联表带出，未关联时为 null） */
    /** 业务字段：itemName */
    private String itemName;

    /** 困难等级快照编码（提交时未认定则为 null；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难） */
    /** 业务字段：difficultyLevel */
    private String difficultyLevel;

    /** 困难等级文案（difficultyLevel 为 null 时保持 null） */
    /** 业务字段：difficultyLevelText */
    private String difficultyLevelText;

    /** 申请金额（元），精确到分 */
    /** 业务字段：amount */
    private BigDecimal amount;
    /** 申请理由（≤1000 字符） */
    /** 失败原因 */
    private String reason;

    /** 学生上传的证明材料（null=无附件） */
    private List<AidAttachmentVO> attachments;
    /** 资助申请状态（0待评议 1待学院审核 2待学院复审 3已通过 4未通过） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 资助申请状态文案（如 待评议） */
    /** 状态文案 */
    private String statusText;

    /** 结论备注（可空，≤500 字符） */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
