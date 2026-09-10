package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.EduMajor;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 专业响应模型
 *
 * <p>专业出参 VO。collegeName 不在实体里——由 EduMajorMapper.xml 的 LEFT JOIN edu_college 带出
 * （联表装配的典型示例）。</p>
 */
@Data
public class EduMajorVO {

    /** 专业主键 ID（来自 edu_major.id，不会为 null） */
    private Long id;
    /** 专业编码（UNIQUE KEY uk_major_code，全局唯一），如 SE（来自 edu_major.major_code，不会为 null） */
    private String majorCode;
    /** 专业名称，如 软件工程（来自 edu_major.major_name，不会为 null） */
    private String majorName;
    /** 所属学院 ID（→edu_college.id；来自 edu_major.college_id，不会为 null） */
    private Long collegeId;

    /** 学院名称（联表查询填充：LEFT JOIN edu_college ON edu_college.id = edu_major.college_id，未关联时为 null；
     *  正常数据下必有值——XML 注释亦注明「这里必有值」） */
    private String collegeName;

    /** 显示排序：整数，越小越靠前（列表 ORDER BY college_id ASC, sort ASC, id ASC）；来自 edu_major.sort，不会为 null，DB 默认 0 */
    private Integer sort;
    /** 状态：0正常 1停用（来自 edu_major.status，不会为 null，DB 默认 0） */
    private Integer status;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；来自 edu_major.create_time，不会为 null */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（基础字段拷贝，collegeName 由 XML 查询时直接映射到同名属性） */
    public static EduMajorVO from(EduMajor major) {
        EduMajorVO vo = new EduMajorVO();
        BeanUtils.copyProperties(major, vo);
        return vo;
    }
}
