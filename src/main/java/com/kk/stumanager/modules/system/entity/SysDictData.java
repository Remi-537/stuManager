package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典数据实体
 *
 * 对应表：sys_dict_data。某个字典类型下的一个可选值：label 给人看、value 存库（业务表引用的是 value）。
 * 示例：gender 类型下的「男」= 1。
 */
@Data
public class SysDictData {

    /** 主键 ID */
    private Long id;

    /** 所属字典类型编码，如 gender、leave_type */
    private String dictCode;

    /** 展示标签（给人看），如 男 */
    private String dictLabel;

    /** 存储值（存库/业务表引用），如 1 */
    private String dictValue;

    /** 显示排序（升序） */
    private Integer sort;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间。格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;

}
