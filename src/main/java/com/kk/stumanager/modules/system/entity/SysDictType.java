package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典类型实体
 *
 * 对应表：sys_dict_type。字典的「分类」：一个类型下挂多条字典数据（如 gender → 未知/男/女）。
 */
@Data
public class SysDictType {

    /** 主键 ID */
    private Long id;

    /** 类型编码（唯一，业务表引用它），如 gender */
    private String dictCode;

    /** 类型名称（给人看），如 性别 */
    private String dictName;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间。格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
