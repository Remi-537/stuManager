package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.EduMajor;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 专业出参 VO。
 *
 * collegeName 不在实体里——由 XML 的 LEFT JOIN edu_college 带出（联表装配的典型示例）。
 */
@Data
public class EduMajorVO {

    private Long id;
    private String majorCode;
    private String majorName;
    private Long collegeId;

    /** 所属学院名称（JOIN 带出，Entity 没有该字段） */
    private String collegeName;

    private Integer sort;
    private Integer status;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（基础字段拷贝，collegeName 由 XML 查询时直接映射到同名属性） */
    public static EduMajorVO from(EduMajor major) {
        EduMajorVO vo = new EduMajorVO();
        BeanUtils.copyProperties(major, vo);
        return vo;
    }
}
