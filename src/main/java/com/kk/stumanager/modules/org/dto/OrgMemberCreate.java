package com.kk.stumanager.modules.org.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 添加组织成员入参
 *
 * 同一组织同一学生只能有一条在册记录（uk_unit_student 唯一键兜底）；
 * 正职（1）可多人——学生会主席团 3 人，不做唯一校验。
 */
@Data
public class OrgMemberCreate {

    /** 学生档案 ID（必填，stu_student.id；前端用学生远程搜索选择） */
    /** 学生档案ID */
    @NotNull(message = "请选择学生")
    private Long studentId;

    /** 身份：1正职 2副职 3团委副书记 4干事 5成员（必填） */
    /** 业务字段：memberRole */
    @NotNull(message = "请选择身份")
    @Min(value = 1, message = "身份只能为 1~5")
    @Max(value = 5, message = "身份只能为 1~5")
    private Integer memberRole;

    /** 加入日期（可空，默认今天，格式 yyyy-MM-dd） */
    /** 业务字段：joinDate */
    private LocalDate joinDate;

    /** 备注（可空，≤255 字；可记具体称谓，如"宣传部部长"） */
    /** 备注 */
    @Size(max = 255, message = "备注最长 255 字")
    private String remark;
}
