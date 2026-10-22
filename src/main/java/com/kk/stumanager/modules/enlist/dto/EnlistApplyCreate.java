package com.kk.stumanager.modules.enlist.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 应征登记入参（学生本人）
 *
 * 登记人由登录态推导（学生只能给自己登记）；一人一年一条，当年已有在途记录时不可重复登记。
 */
@Data
public class EnlistApplyCreate {

    /** 应征年份（必填，格式 yyyy） */
    /** 业务字段：applyYear */
    @NotBlank(message = "应征年份不能为空")
    @Pattern(regexp = "^\\d{4}$", message = "应征年份格式应为 yyyy")
    private String applyYear;

    /** 军种意向（必填）：1陆军 2海军 3空军 4火箭军 5武警 6其他 */
    /** 业务字段：branch */
    @NotNull(message = "军种意向不能为空")
    @Min(value = 1, message = "军种意向取值 1~6")
    @Max(value = 6, message = "军种意向取值 1~6")   // 第 41 课：TINYINT 不校验范围，脏码入库翻译才暴雷
    private Integer branch;

    /** 联系电话（可空，最长 20 个字符） */
    /** 业务字段：contactPhone */
    @Size(max = 20, message = "联系电话最长 20 个字符")
    private String contactPhone;

    /** 备注（可空，最长 500 个字符） */
    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
