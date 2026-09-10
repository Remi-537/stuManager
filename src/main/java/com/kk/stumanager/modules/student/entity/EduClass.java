package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 班级实体：与 edu_class 表一一对应（手写 SQL 风格）。
 *
 * 与专业实体的区别：多了一个 majorId（第二级逻辑外键）和 grade（年级）字段。
 * collegeName/majorName 不在实体里——展示靠 XML 三表 JOIN 带出（见 EduClassVO）。
 */
@Data
public class EduClass {

    /** 主键 ID（自增） */
    private Long id;

    /** 班级编码（唯一），如 SE2401 */
    private String classCode;

    /** 班级名称，如 2024级软件工程1班 */
    private String className;

    /** 年级，如 2024 */
    private String grade;

    /** 所属学院 ID（逻辑外键 → edu_college.id） */
    private Long collegeId;

    /** 所属专业 ID（逻辑外键 → edu_major.id；要求该专业必须属于上面的学院） */
    private Long majorId;

    /** 辅导员 ID（→sys_user.id；数据权限「本班」的来源，第 9 课增补） */
    private Long counselorId;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
