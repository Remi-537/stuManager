package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.EduClass;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 班级出参 VO。
 *
 * collegeName / majorName 不在实体里——由 XML 的两次 LEFT JOIN 带出（三表联查的典型示例）。
 */
@Data
public class EduClassVO {

    private Long id;
    private String classCode;
    private String className;
    private String grade;
    private Long collegeId;

    /** 所属学院名称（JOIN edu_college 带出） */
    private String collegeName;

    private Long majorId;

    /** 所属专业名称（JOIN edu_major 带出） */
    private String majorName;

    /** 辅导员 ID（第 9 课增补） */
    private Long counselorId;

    /** 辅导员姓名（JOIN sys_user 带出） */
    private String counselorName;

    private Integer sort;
    private Integer status;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（基础字段拷贝；两个名称字段由 XML 查询时直接映射到同名属性） */
    public static EduClassVO from(EduClass eduClass) {
        EduClassVO vo = new EduClassVO();
        BeanUtils.copyProperties(eduClass, vo);
        return vo;
    }
}
