package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysDictType;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统字典类型响应模型
 *
 * <p>系统维护模块字典类型出参 VO：用于字典类型分页列表与详情接口。</p>
 */
@Data
public class SysDictTypeVO {

    /** 主键 ID（来自 sys_dict_type.id，不会为 null） */
    private Long id;
    /** 类型编码（来自 sys_dict_type.dict_code，全局唯一，不会为 null）：如 gender / user_status / leave_type；业务引用键，不可修改 */
    private String dictCode;
    /** 类型名称（来自 sys_dict_type.dict_name，不会为 null）：如 性别 */
    private String dictName;
    /** 状态：0正常 1停用（来自 sys_dict_type.status，不会为 null；列表查询未按状态过滤，停用类型也会返回） */
    private Integer status;
    /** 备注（来自 sys_dict_type.remark，可为 null） */
    private String remark;
    /** 创建时间（来自 sys_dict_type.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601） */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（照 SysRoleVO.from 抄） */
    public static SysDictTypeVO from(SysDictType dictType) {
        SysDictTypeVO vo = new SysDictTypeVO();
        BeanUtils.copyProperties(dictType, vo);
        return vo;
    }
}
