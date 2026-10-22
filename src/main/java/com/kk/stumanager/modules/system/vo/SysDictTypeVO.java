package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.modules.system.entity.SysDictType;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统字典类型响应模型
 *
 * 系统维护模块字典类型出参 VO：用于字典类型分页列表与详情接口。
 */
@Data
public class SysDictTypeVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 类型编码（全局唯一，不可修改）：如 gender / leave_type */
    /** 业务字段：dictCode */
    private String dictCode;
    /** 类型名称（如 性别） */
    /** 业务字段：dictName */
    private String dictName;
    /** 状态：0正常 1停用（列表查询未按状态过滤） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
    /** 备注（可空） */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换 */
    public static SysDictTypeVO from(SysDictType dictType) {
        SysDictTypeVO vo = new SysDictTypeVO();
        BeanUtils.copyProperties(dictType, vo);
        return vo;
    }
}
