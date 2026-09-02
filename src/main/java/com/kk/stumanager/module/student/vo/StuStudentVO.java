package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.StuStudent;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学生档案出参 VO。
 *
 * username/userNo（账号信息）与 className/collegeName/majorName（班级链信息）都不在实体里，
 * 由 XML 的五表 LEFT JOIN 一次带出——「Entity 不出网、VO 按需组装」的典型落地。
 */
@Data
public class StuStudentVO {

    private Long id;
    private Long userId;

    /** 登录账号（JOIN sys_user 带出） */
    private String username;

    /** 学号（JOIN sys_user.user_no 带出，唯一主权） */
    private String userNo;

    private String name;
    private Integer gender;
    private LocalDate birthDate;

    /** 身份证号（Service 层已脱敏：保留前 4 后 4） */
    private String idCard;

    private String phone;
    private String nativePlace;
    private Long classId;

    /** 班级名称（JOIN edu_class 带出） */
    private String className;

    private Long collegeId;

    /** 学院名称（JOIN edu_college 带出） */
    private String collegeName;

    private Long majorId;

    /** 专业名称（JOIN edu_major 带出） */
    private String majorName;

    private String enrollYear;
    private Integer status;
    private String dormBuilding;
    private String dormRoom;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（基础字段拷贝；联表字段由 XML 查询时直接映射到同名属性） */
    public static StuStudentVO from(StuStudent student) {
        StuStudentVO vo = new StuStudentVO();
        BeanUtils.copyProperties(student, vo);
        return vo;
    }
}
