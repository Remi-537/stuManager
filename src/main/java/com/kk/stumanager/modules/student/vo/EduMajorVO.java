package com.kk.stumanager.modules.student.vo;

import com.kk.stumanager.modules.student.entity.EduMajor;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 专业响应模型
 *
 * 专业出参。collegeName 由查询一并带出。
 */
@Data
public class EduMajorVO {

    /** 专业 ID */
    /** 记录ID */
    private Long id;
    /** 专业编码，全局唯一，如 SE */
    /** 业务字段：majorCode */
    private String majorCode;
    /** 专业名称，如 软件工程 */
    /** 专业名称 */
    private String majorName;
    /** 所属学院 ID */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 学院名称。联表带出，未关联时为 null */
    /** 学院名称 */
    private String collegeName;

    /** 显示排序：越小越靠前，默认 0 */
    /** 显示顺序 */
    private Integer sort;
    /** 状态：0正常 1停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /**
     * 实体转 VO
     *
     * 基础字段直接拷贝，联表字段在查询时已映射到同名属性。
     */
    public static EduMajorVO from(EduMajor major) {
        EduMajorVO vo = new EduMajorVO();
        BeanUtils.copyProperties(major, vo);
        return vo;
    }
}
