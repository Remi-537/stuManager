package com.kk.stumanager.modules.student.vo;

import com.kk.stumanager.modules.student.entity.EduClass;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 班级响应模型
 *
 * 班级出参。collegeName / majorName / counselorName 由查询一并带出。
 */
@Data
public class EduClassVO {

    /** 班级 ID */
    private Long id;
    /** 班级编码，全局唯一，如 SE2401 */
    private String classCode;
    /** 班级名称，如 2024级软件工程1班 */
    private String className;
    /** 年级：格式 yyyy，如 2024 */
    private String grade;
    /** 所属学院 ID */
    private Long collegeId;

    /** 学院名称。联表带出，未关联时为 null */
    private String collegeName;

    /** 所属专业 ID，须属于所属学院 */
    private Long majorId;

    /** 专业名称。联表带出，未关联时为 null */
    private String majorName;

    /** 辅导员用户 ID；为 null 表示未指定辅导员 */
    private Long counselorId;

    /** 辅导员姓名。联表带出，未关联时为 null */
    private String counselorName;

    /** 显示排序：越小越靠前，默认 0 */
    private Integer sort;
    /** 状态：0正常 1停用 */
    private Integer status;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;

    /**
     * 实体转 VO
     *
     * 基础字段直接拷贝，联表字段在查询时已映射到同名属性。
     */
    public static EduClassVO from(EduClass eduClass) {
        EduClassVO vo = new EduClassVO();
        BeanUtils.copyProperties(eduClass, vo);
        return vo;
    }
}
