package com.kk.stumanager.module.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysDictData {

    private Long id;
    private String dictCode;      // 所属类型编码（外键逻辑关联）
    private String dictLabel;     // 展示标签，如 男
    private String dictValue;     // 存储值，如 0
    private Integer sort;         // 显示排序
    private Integer status;
    private String remark;
    private LocalDateTime createTime;

}
