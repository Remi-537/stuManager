package com.kk.stumanager.module.party.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// ============================================================
// 第 17 课 · 建档入参
// 类声明已写好；字段由你写（去掉「// 」照敲）。
// 【知识点】profileType 可空（null → Service 默认 3 团员）：
//   建档场景多是"新入学的团员"，让默认值替用户少填一项。
// ============================================================
import lombok.Data;

@Data
public class PartyProfileCreate {

    // 学生档案ID（必填）
    // @NotNull(message = "学生不能为空")
    // private Long studentId;

    // 档案身份：1党员 2预备党员 3团员（可空，Service 默认 3）
    // @Min(value = 1, message = "档案身份只能为 1~3")
    // @Max(value = 3, message = "档案身份只能为 1~3")
    // private Integer profileType;

    // 所在支部（可空）
    // @Size(max = 100, message = "支部名称最长 100 个字符")
    // private String branchName;

    // 入团/入党日期（可空，LocalDate）
    // private java.time.LocalDate joinDate;

    // 备注
    // @Size(max = 500, message = "备注最长 500 个字符")
    // private String remark;
}
