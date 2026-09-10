package com.kk.stumanager.modules.disc.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 违纪事件实体：与 disc_case 表一一对应。
 *
 * 【知识点①】实体字段类型与数据库列的对应关系（第 2 课讲过，这里复习）：
 *   BIGINT → Long、VARCHAR → String、TINYINT → Integer、DATETIME → LocalDateTime。
 *
 * 【知识点②】Lombok @Data 的边界：
 *   @Data 生成 getter/setter/toString/equals/hashCode；Jackson 把对象转 JSON 靠 getter。
 *   注意：@Data 生成的 equals 是"所有字段相等"——实体一般只用它的 getter/setter，
 *   真正需要业务比较（如"按 id 判等"）时再手动重写，别迷信工具生成的方法。
 *
 * 【知识点③】审计字段的语义（审计类模块的标配）：
 *   reporter_id（谁登记的）、create_time（什么时候）——出事之后"谁在什么时候做了什么"全靠它们。
 *   与第 12 课 sys_message"事实不可篡改"是同一套思想。
 */
@Data
public class DiscCase {

    /** 主键（自增，insert 后回填） */
    private Long id;

    /** 违纪学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 违纪发生时间 */
    private LocalDateTime occurTime;

    /** 违纪地点 */
    private String location;

    /** 违纪事实描述 */
    private String description;

    /** 登记人ID（→sys_user.id） */
    private Long reporterId;

    /** 事件状态：0待处理 1已处分 */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
