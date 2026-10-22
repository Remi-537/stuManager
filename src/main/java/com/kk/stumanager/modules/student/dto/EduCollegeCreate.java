package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学院新增/编辑入参
 *
 * 新增（POST /edu/college）与编辑（PUT /edu/college/{id}）共用；编辑时 collegeCode 不可改——它是业务引用键。
 */
@Data
public class EduCollegeCreate {

    /** 学院编码：必填，2~20 个字符，未删除记录内唯一，软删后可复用（编辑时不可修改） */
    /** 业务字段：collegeCode */
    @NotBlank(message = "学院编码不能为空")
    @Size(min = 2, max = 20, message = "学院编码长度需在 2~20 之间")
    private String collegeCode;

    /** 学院名称：必填，最长 50 个字符，如 计算机学院 */
    /** 学院名称 */
    @NotBlank(message = "学院名称不能为空")
    private String collegeName;

    /** 显示排序：可空，默认 0；值越小越靠前，取值范围 ≥0 */
    /** 显示顺序 */
    private Integer sort;

    /** 状态：可空，默认 0；取值范围 0正常 / 1停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
}
