package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.EduCollege;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 学院出参 VO（出网必经 VO，惯例同阶段一）。
 */
@Data
public class EduCollegeVO {

    private Long id;
    private String collegeCode;
    private String collegeName;
    private Integer sort;
    private Integer status;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换 */
    public static EduCollegeVO from(EduCollege college) {
        EduCollegeVO vo = new EduCollegeVO();
        BeanUtils.copyProperties(college, vo);
        return vo;
    }
}
