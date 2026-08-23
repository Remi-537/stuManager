package com.kk.stumanager.module.student.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学院实体：与 edu_college 表一一对应（MyBatis-Plus 注解版实体）。
 *
 * MP 三个核心注解：
 * {@code @TableName} 表名映射（类名与表名不一致时必写）；
 * {@code @TableId(type = IdType.AUTO)} 主键 + 数据库自增；
 * {@code @TableLogic} 逻辑删除（yml 全局已配 deleted，此注解显式声明更清晰）。
 */
@Data
@TableName("edu_college")
public class EduCollege {

    /** 主键 ID（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 学院编码（唯一），如 CS */
    private String collegeCode;

    /** 学院名称，如 计算机学院 */
    private String collegeName;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除（@TableLogic：select 自动过滤、delete 自动变软删） */
    @TableLogic
    private Integer deleted;

    /** 创建时间（insert 时手动填充 LocalDateTime.now()） */
    private LocalDateTime createTime;
}
