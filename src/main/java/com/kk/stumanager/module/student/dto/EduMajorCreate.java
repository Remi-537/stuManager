package com.kk.stumanager.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 专业新增/编辑入参（共用；编辑时 majorCode 不可改——业务引用键）。
 */
@Data
public class EduMajorCreate {

    /** 专业编码（唯一，2~20 位），如 SE */
    @NotBlank(message = "专业编码不能为空")
    @Size(min = 2, max = 20, message = "专业编码长度需在 2~20 之间")
    private String majorCode;

    /** 专业名称 */
    @NotBlank(message = "专业名称不能为空")
    private String majorName;

    /** 所属学院 ID（必填；Service 会校验学院存在——逻辑外键的应用层校验） */
    @NotNull(message = "所属学院不能为空")
    private Long collegeId;

    /** 显示排序（可空，默认 0） */
    private Integer sort;

    /** 状态：0正常 1停用（可空，默认 0） */
    private Integer status;
}
