package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SysDictTypeCreate {

    @NotBlank(message = "字典编码不可为空")
    @Size(min = 2, max = 50, message = "字典编码长度需在 2~50 之间")
    private String dictCode;

    @NotBlank(message = "字典名称不可为空")
    private String dictName;

    private String remark;

    private Integer status;

}
