package com.kk.stumanager.modules.student.vo;

import com.kk.stumanager.modules.student.entity.EduCollege;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 学院响应模型
 *
 * 学院出参。学院无联表字段，字段含义与实体一致。
 */
@Data
public class EduCollegeVO {

    /** 学院 ID */
    /** 记录ID */
    private Long id;
    /** 学院编码，全局唯一，如 CS */
    /** 业务字段：collegeCode */
    private String collegeCode;
    /** 学院名称，如 计算机学院 */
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

    /** 实体 -> VO 转换 */
    public static EduCollegeVO from(EduCollege college) {
        EduCollegeVO vo = new EduCollegeVO();
        BeanUtils.copyProperties(college, vo);
        return vo;
    }
}
