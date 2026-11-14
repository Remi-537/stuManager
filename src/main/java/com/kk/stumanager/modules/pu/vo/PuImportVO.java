package com.kk.stumanager.modules.pu.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** PU 截图导入出参（学生本人视图与教师审核视图共用）。 */
@Data
public class PuImportVO {

    private Long id;

    private Long studentId;

    /** 学号（sys_user.user_no，缺省回退 username） */
    private String studentNo;

    private String studentName;

    private String className;

    private String collegeName;

    private String academicYear;

    private String fileUrl;

    private String fileName;

    private Integer fileSize;

    private Integer status;

    private String statusText;

    private BigDecimal totalPu;

    private String detectedYear;

    private String detectedName;

    private String detectedNo;

    private Integer identityStatus;

    private String identityMessage;

    private String errorMessage;

    private String reviewRemark;

    private LocalDateTime reviewTime;

    private LocalDateTime createTime;

    /** 分类明细（仅详情/本人列表填充） */
    private List<PuImportCategoryVO> categories;
}