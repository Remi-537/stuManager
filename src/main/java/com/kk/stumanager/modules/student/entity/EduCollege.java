package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学院实体
 *
 * 对应表：edu_college。逻辑删除由手写 SQL 控制（deleted = 0 为有效数据）。
 */
@Data
public class EduCollege {

    /** 主键 ID */
    private Long id;

    /** 学院编码（唯一），如 CS */
    private String collegeCode;

    /** 学院名称，如 计算机学院 */
    private String collegeName;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间。格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
