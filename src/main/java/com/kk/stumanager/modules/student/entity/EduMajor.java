package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 专业实体：与 edu_major 表一一对应（手写 SQL 风格）。
 */
@Data
public class EduMajor {

    /** 主键 ID（自增） */
    private Long id;

    /** 专业编码（唯一），如 SE */
    private String majorCode;

    /** 专业名称，如 软件工程 */
    private String majorName;

    /** 所属学院 ID（逻辑外键 → edu_college.id，展示学院名靠 JOIN） */
    private Long collegeId;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
