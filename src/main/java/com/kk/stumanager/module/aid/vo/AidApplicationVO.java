package com.kk.stumanager.module.aid.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资助申请响应模型
 *
 * <p>对应接口：GET /aid/apply/page（资助申请分页，dean/书记本院、辅导员本班、学生本人可见）。
 *
 * <p>itemName 由 XML JOIN 资助项目带出；difficultyLevelText/statusText 由 Service 翻译。
 */
@Data
public class AidApplicationVO {

    /** 资助申请ID（主键，不可为 null；来源：aid_application.id） */
    private Long id;
    /** 学生档案ID（不可为 null；来源：aid_application.student_id → stu_student.id） */
    private Long studentId;

    /** 学生姓名（联表查询填充，未关联时为 null；来源：stu_student.name） */
    private String studentName;

    /** 班级名称（联表查询填充，未关联时为 null；来源：edu_class.class_name） */
    private String className;

    /** 资助项目ID（不可为 null；来源：aid_application.fund_item_id → aid_fund_item.id） */
    private Long fundItemId;

    /** 项目名称（联表查询填充，未关联时为 null；来源：aid_fund_item.item_name） */
    private String itemName;

    /** 困难等级快照编码（可为 null，提交时未认定困难等级则为 null；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难；来源：aid_application.difficulty_level，提交时从认定结果复制、此后不随源数据变化） */
    private String difficultyLevel;

    /** 困难等级文案（来源：Service 用字典 difficulty_level 的 dict_label 翻译；difficultyLevel 为 null 时保持 null） */
    private String difficultyLevelText;

    /** 申请金额（元）（不可为 null，DECIMAL(10,2) 精确到分；来源：aid_application.amount，提交时从项目金额复制、此后不随项目变化） */
    private BigDecimal amount;
    /** 申请理由（不可为 null，≤1000 字符；来源：aid_application.reason） */
    private String reason;
    /** 资助申请状态（不可为 null；0待评议 1待学院审核 2待学校审定 3已通过 4未通过；来源：aid_application.status，字典取自 AidApplicationStatus 枚举） */
    private Integer status;

    /** 资助申请状态文案（不可为 null；来源：Service 用 AidApplicationStatus.of(status).getText() 翻译，如 待评议） */
    private String statusText;

    /** 结论备注（可为 null，≤500 字符；来源：aid_application.remark——待确认：当前写入链路未对该列赋值，实际恒为 null） */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：aid_application.create_time） */
    private LocalDateTime createTime;
}
