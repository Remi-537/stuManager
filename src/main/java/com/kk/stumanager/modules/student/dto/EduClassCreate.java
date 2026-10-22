package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 班级新增/编辑入参
 *
 * 新增（POST /edu/class）与编辑（PUT /edu/class/{id}）共用；编辑时 classCode 不可改——它是业务引用键。
 *
 * 校验注解：@NotBlank 拦截 null + 空串 + 纯空格；@NotNull 只拦截 null；@Size 限长度。
 */
@Data
public class EduClassCreate {

    /** 班级编码：必填，2~20 个字符，未删除记录内唯一，软删后可复用（编辑时不可修改） */
    /** 业务字段：classCode */
    @NotBlank(message = "班级编码不能为空")
    @Size(min = 2, max = 20, message = "班级编码长度需在 2~20 之间")
    private String classCode;

    /** 班级名称：必填，最长 50 个字符，如 2024级软件工程1班 */
    /** 班级名称 */
    @NotBlank(message = "班级名称不能为空")
    private String className;

    /** 年级：必填，4~10 个字符，如 2024 */
    /** 业务字段：grade */
    @NotBlank(message = "年级不能为空")
    @Size(min = 4, max = 10, message = "年级长度需在 4~10 之间")
    private String grade;

    /** 所属学院 ID：必填，须为已存在的学院 */
    /** 业务字段：collegeId */
    @NotNull(message = "所属学院不能为空")
    private Long collegeId;

    /** 所属专业 ID：必填，须属于所选学院 */
    /** 业务字段：majorId */
    @NotNull(message = "所属专业不能为空")
    private Long majorId;

    /** 学院编码：可空，最长 20 位；与 collegeId 二选一，collegeId 优先 */
    /** 业务字段：collegeCode */
    @Size(max = 20, message = "学院编码最长 20 位")
    private String collegeCode;

    /** 专业编码：可空，最长 20 位；与 majorId 二选一，majorId 优先 */
    /** 业务字段：majorCode */
    @Size(max = 20, message = "专业编码最长 20 位")
    private String majorCode;

    /** 辅导员 ID：可空，须为已存在的用户 */
    /** 业务字段：counselorId */
    private Long counselorId;

    /** 显示排序：可空，默认 0；值越小越靠前，取值范围 ≥0 */
    /** 显示顺序 */
    private Integer sort;

    /** 状态：可空，默认 0；取值范围 0正常 / 1停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
}
