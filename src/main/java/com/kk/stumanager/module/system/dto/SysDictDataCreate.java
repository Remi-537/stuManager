package com.kk.stumanager.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 字典数据新增/修改入参（新增与修改共用；修改时 dictCode/dictValue 不可变更）。
 */
@Data
public class SysDictDataCreate {

    /** 所属字典类型编码：必填，须与已存在的类型编码一致（逻辑关联 sys_dict_type.dict_code，如 gender）；修改时不可变更 */
    @NotBlank(message = "字典编码不可为空！")
    private String dictCode;

    /** 字典标签：必填，≤100 字，前端下拉/表格展示的文字（如 男） */
    @NotBlank(message = "字典标签不可为空！")
    private String dictLabel;

    /** 字典值：必填，≤100 字，同一类型下唯一；作为业务表引用值，修改时不可变更 */
    @NotBlank(message = "字典值不可为空！")
    private String dictValue;   // 值必须是字符串（如 '0'、'sick'）——业务表引用的是这个字符串

    /** 排序：可空，不传默认 0；数值越小越靠前 */
    private Integer sort;

    /** 状态：可空，不传默认 0；取值 0 正常 / 1 停用（仅 0 出现在下拉接口中） */
    private Integer status;

    /** 备注：可空，≤255 字，数据项说明 */
    private String remark;

}
