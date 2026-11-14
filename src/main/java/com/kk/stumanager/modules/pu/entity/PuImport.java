package com.kk.stumanager.modules.pu.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PU 截图导入批次（pu_import）。
 *
 * 一行对应学生上传的一张截图及其识别/审核状态；分类明细在 pu_import_category。
 * raw_result 保存 AI 原始输出（截断），排查"为什么识别错"时不用重新调模型。
 */
@Data
public class PuImport {

    private Long id;

    /** 学生档案 ID（stu_student.id） */
    private Long studentId;

    /** 上传人登录账号 ID（sys_user.id） */
    private Long userId;

    /** 归属学年（学生选择；识别结果必须与之一致） */
    private String academicYear;

    /** 截图访问地址（上传接口返回） */
    private String fileUrl;

    private String fileName;

    private Integer fileSize;

    /** 0待识别 1识别中 2待审核 3已生效 4已驳回 5识别失败 6已被替换 */
    private Integer status;

    /** 识别出的 PU 总分 */
    private BigDecimal totalPu;

    /** 识别出的学年文本（ALL=全部） */
    private String detectedYear;

    private String detectedName;

    private String detectedNo;

    /** 0未校验 1通过 2不通过 */
    private Integer identityStatus;

    private String identityMessage;

    /** AI 原始 JSON（截断到 8000 字符） */
    private String rawResult;

    private String errorMessage;

    private String reviewRemark;

    private Long reviewerId;

    private LocalDateTime reviewTime;

    private Integer attemptCount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}