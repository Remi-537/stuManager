package com.kk.stumanager.module.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysDictType {

    private Long id;              // 主键
    private String dictCode;      // 类型编码（唯一），如 gender
    private String dictName;      // 类型名称，如 性别
    private Integer status;       // 0正常 1停用
    private String remark;        // 备注
    private LocalDateTime createTime;
// 提示：实体类结构对照 SysRole（角色实体就是你的模板）
}
