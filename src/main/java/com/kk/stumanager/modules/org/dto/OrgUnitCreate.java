package com.kk.stumanager.modules.org.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 组织新建/编辑入参
 *
 * 编号与类型一经创建不可修改（编号是外部引用锚点，类型变更会破坏层级语义）；
 * 挂靠学院可空——空则取操作人所属学院（院级口径：组织必属一个学院）。
 */
@Data
public class OrgUnitCreate {

    /** 组织编号（可空，≤50 字符；空则自动生成，未删除记录内唯一，软删后可复用） */
    /** 业务字段：unitCode */
    @Size(max = 50, message = "组织编号最长 50 字符")
    private String unitCode;

    /** 组织名称（必填，≤100 字；同学院内不可重名） */
    /** 业务字段：unitName */
    @NotBlank(message = "组织名称不能为空")
    @Size(max = 100, message = "组织名称最长 100 字")
    private String unitName;

    /** 类型：1社团 2学生会（必填） */
    /** 业务字段：unitType */
    @NotNull(message = "请选择组织类型")
    @Min(value = 1, message = "组织类型只能为 1~3")
    @Max(value = 3, message = "组织类型只能为 1~3")
    private Integer unitType;

    /** 上级组织 ID（可空，0=顶层；成立"部门"时指向所属学生会） */
    /** 业务字段：parentId */
    private Long parentId;

    /** 挂靠学院 ID（可空；空则取操作人所属学院） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 指导老师（可空，≤50 字；团委书记属老师范畴） */
    /** 业务字段：advisor */
    @Size(max = 50, message = "指导老师最长 50 字")
    private String advisor;

    /** 组织简介（可空，≤500 字） */
    /** 业务字段：description */
    @Size(max = 500, message = "组织简介最长 500 字")
    private String description;

    /** 成立日期（可空，格式 yyyy-MM-dd） */
    /** 业务字段：foundedDate */
    private LocalDate foundedDate;

    /** 排序号（可空，默认 0） */
    /** 显示顺序 */
    private Integer sort;
}
