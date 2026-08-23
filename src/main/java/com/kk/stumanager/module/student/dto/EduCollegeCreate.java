package com.kk.stumanager.module.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学院新增/编辑入参（共用；编辑时 collegeCode 不可改——业务引用键）。
 */
@Data
public class EduCollegeCreate {

    /** 学院编码（唯一，2~20 位），如 CS */
    @NotBlank(message = "学院编码不能为空")
    @Size(min = 2, max = 20, message = "学院编码长度需在 2~20 之间")
    private String collegeCode;

    /** 学院名称 */
    @NotBlank(message = "学院名称不能为空")
    private String collegeName;

    /** 显示排序（可空，默认 0） */
    private Integer sort;

    /** 状态：0正常 1停用（可空，默认 0） */
    private Integer status;
}
