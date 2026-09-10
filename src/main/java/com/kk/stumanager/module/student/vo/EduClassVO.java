package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.EduClass;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 班级响应模型
 *
 * <p>班级出参 VO。collegeName / majorName / counselorName 不在实体里——由 EduClassMapper.xml 的
 * 三次 LEFT JOIN（edu_college、edu_major、sys_user）带出（三表联查 + 辅导员姓名的典型示例）。</p>
 */
@Data
public class EduClassVO {

    /** 班级主键 ID（来自 edu_class.id，不会为 null） */
    private Long id;
    /** 班级编码（UNIQUE KEY uk_class_code，全局唯一），如 SE2401（来自 edu_class.class_code，不会为 null） */
    private String classCode;
    /** 班级名称，如 2024级软件工程1班（来自 edu_class.class_name，不会为 null） */
    private String className;
    /** 年级：字符串格式 yyyy，如 2024（VARCHAR(10)）；来自 edu_class.grade，不会为 null */
    private String grade;
    /** 所属学院 ID（→edu_college.id；来自 edu_class.college_id，不会为 null） */
    private Long collegeId;

    /** 学院名称（联表查询填充：LEFT JOIN edu_college ON edu_college.id = edu_class.college_id；未关联时为 null） */
    private String collegeName;

    /** 所属专业 ID（→edu_major.id；来自 edu_class.major_id，不会为 null；业务要求该专业必须属于上面的学院） */
    private Long majorId;

    /** 专业名称（联表查询填充：LEFT JOIN edu_major ON edu_major.id = edu_class.major_id；未关联时为 null） */
    private String majorName;

    /** 辅导员 ID（→sys_user.id；来自 edu_class.counselor_id，可为 null——NULL 表示未指定辅导员；数据权限「本班」的来源，第 9 课增补） */
    private Long counselorId;

    /** 辅导员姓名（联表查询填充：LEFT JOIN sys_user ON sys_user.id = edu_class.counselor_id，取 sys_user.real_name AS counselor_name；未关联时为 null） */
    private String counselorName;

    /** 显示排序：整数，越小越靠前（列表 ORDER BY college_id ASC, major_id ASC, sort ASC, id ASC）；来自 edu_class.sort，不会为 null，DB 默认 0 */
    private Integer sort;
    /** 状态：0正常 1停用（来自 edu_class.status，不会为 null，DB 默认 0） */
    private Integer status;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；来自 edu_class.create_time，不会为 null */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（基础字段拷贝；两个名称字段由 XML 查询时直接映射到同名属性） */
    public static EduClassVO from(EduClass eduClass) {
        EduClassVO vo = new EduClassVO();
        BeanUtils.copyProperties(eduClass, vo);
        return vo;
    }
}
