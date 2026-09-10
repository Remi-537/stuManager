package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.EduCollege;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 学院响应模型
 *
 * <p>学院出参 VO（出网必经 VO，惯例同阶段一）。EduCollegeController 读出实体后用
 * {@code EduCollegeVO.from(Entity)} 逐条转换；学院无联表字段，字段含义与 edu_college 表一致。</p>
 */
@Data
public class EduCollegeVO {

    /** 学院主键 ID（来自 edu_college.id，不会为 null） */
    private Long id;
    /** 学院编码（UNIQUE KEY uk_college_code，全局唯一），如 CS（来自 edu_college.college_code，不会为 null） */
    private String collegeCode;
    /** 学院名称，如 计算机学院（来自 edu_college.college_name，不会为 null） */
    private String collegeName;
    /** 显示排序：整数，越小越靠前（列表 ORDER BY sort ASC, id ASC）；来自 edu_college.sort，不会为 null，DB 默认 0 */
    private Integer sort;
    /** 状态：0正常 1停用（来自 edu_college.status，不会为 null，DB 默认 0） */
    private Integer status;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；来自 edu_college.create_time，不会为 null */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换 */
    public static EduCollegeVO from(EduCollege college) {
        EduCollegeVO vo = new EduCollegeVO();
        BeanUtils.copyProperties(college, vo);
        return vo;
    }
}
