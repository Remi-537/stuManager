package com.kk.stumanager.module.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体类：与 sys_user 表一一对应（第 2 课版，只有 6 个字段）。
 *
 * 本课知识点：
 * <ul>
 *   <li>@Data：Lombok 注解，编译期为所有字段生成 getter/setter/toString/equals/hashCode，
 *       Jackson 把对象转 JSON 时靠的就是这些 getter；</li>
 *   <li>字段类型与数据库列对应关系：BIGINT→Long、VARCHAR→String、TINYINT→Integer、DATETIME→LocalDateTime；</li>
 *   <li>命名约定：表列用下划线（real_name），Java 字段用驼峰（realName），在 Mapper 的 RowMapper 里手动对应。</li>
 * </ul>
 */
@Data
public class SysUser {

    /** 主键 ID */
    private Long id;

    /** 登录账号 */
    private String username;

    /** 登录密码（第 4 课将改为 BCrypt 密文存储） */
    private String password;

    /** 真实姓名 */
    private String realName;

    /** 用户身份：1教师/管理岗 2学生（学生管理员本质是学生=2） */
    private Integer userType;

    /** 业务编号：学生=学号，教师/管理岗=工号（全局唯一） */
    private String userNo;

    /** 所属学院 ID（教师/管理岗归属；书记「本院」数据权限的来源，第 9 课增补） */
    private Long collegeId;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 状态：0 正常，1 停用 */
    private Integer status;

    /** 逻辑删除：0 正常，1 已删除（回收站，不可登录、列表默认隐藏） */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}