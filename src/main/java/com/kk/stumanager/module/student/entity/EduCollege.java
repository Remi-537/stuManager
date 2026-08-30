package com.kk.stumanager.module.student.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学院实体：与 edu_college 表一一对应（手写 SQL 风格，与阶段一实体同套路）。
 *
 * 注意：不使用 MyBatis-Plus 注解——SQL 全部手写在 resources/mapper/student/EduCollegeMapper.xml，
 * 逻辑删除由 XML 里的 deleted 条件手写控制。
 */
@Data
public class EduCollege {

    /** 主键 ID（自增，insert 用 useGeneratedKeys 回填） */
    private Long id;

    /** 学院编码（唯一），如 CS */
    private String collegeCode;

    /** 学院名称，如 计算机学院 */
    private String collegeName;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除（查询手写 deleted=0，删除手写 UPDATE deleted=1） */
    private Integer deleted;

    /** 创建时间（Service 层填 LocalDateTime.now()） */
    private LocalDateTime createTime;
}
