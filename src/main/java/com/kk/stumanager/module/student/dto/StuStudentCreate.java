package com.kk.stumanager.module.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 学生建档/编辑入参（共用；编辑时 studentNo 不可改——业务引用键）。
 *
 * 建档的连锁反应（第 9 课新知识点）：
 * 学号 = 登录账号 username + 业务编号 user_no + 初始密码 123456 + 学生角色，
 * 由 Service 跨模块调用 system 模块完成（事务双写）。
 */
@Data
public class StuStudentCreate {

    /** 学号（唯一；同时作为登录账号 username 与业务编号 user_no） */
    @NotBlank(message = "学号不能为空")
    @Size(min = 3, max = 50, message = "学号长度需在 3~50 之间")
    private String studentNo;

    /** 姓名 */
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名最长 50 个字符")
    private String name;

    /** 性别：0未知 1男 2女（可空，默认 0） */
    @Min(value = 0, message = "性别只能为 0/1/2")
    @Max(value = 2, message = "性别只能为 0/1/2")
    private Integer gender;

    /** 出生日期（可空） */
    private LocalDate birthDate;

    /** 身份证号（可空，最长 18 位） */
    @Size(max = 18, message = "身份证号最长 18 位")
    private String idCard;

    /** 联系电话 */
    @Size(max = 20, message = "电话最长 20 个字符")
    private String phone;

    /** 籍贯 */
    @Size(max = 100, message = "籍贯最长 100 个字符")
    private String nativePlace;

    /** 所在班级 ID（可空=未分班；Service 校验班级存在） */
    private Long classId;

    /** 所在班级编码（第 10 课加：Excel 导入按编码找班；与 classId 二选一，classId 优先） */
    @Size(max = 20, message = "班级编码最长 20 位")
    private String classCode;

    /** 入学年份，如 2024 */
    @Size(max = 10, message = "入学年份最长 10 个字符")
    private String enrollYear;

    /** 学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍（可空，默认 0） */
    @Min(value = 0, message = "学籍状态只能为 0~4")
    @Max(value = 4, message = "学籍状态只能为 0~4")
    private Integer status;

    /** 宿舍楼 */
    @Size(max = 50, message = "宿舍楼最长 50 个字符")
    private String dormBuilding;

    /** 宿舍号 */
    @Size(max = 50, message = "宿舍号最长 50 个字符")
    private String dormRoom;
}
