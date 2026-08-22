package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SysDictDataCreate {

    @NotBlank(message = "字典编码不可为空！")
    private String dictCode;

    @NotBlank(message = "字典标签不可为空！")
    private String dictLabel;

    @NotBlank(message = "字典值不可为空！")
    private String dictValue;   // 值必须是字符串（如 '0'、'sick'）——业务表引用的是这个字符串

    private Integer sort;
    private Integer status;
    private String remark;

}
