package com.kk.stumanager.modules.org.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 编辑组织成员入参（改身份 / 置退出）
 *
 * 两个动作二选一或同时：改 memberRole；status=2 表示置退出（回填 quit_date，本人可再加入需先删旧行）。
 * 正/副是两道不同的权限闸：改身份要求操作者是该组织的管理者（正职/团委副书记/院级）。
 */
@Data
public class OrgMemberUpdate {

    /** 身份（可空，不改则不传）：1正职 2副职 3团委副书记 4干事 5成员 */
    /** 业务字段：memberRole */
    @Min(value = 1, message = "身份只能为 1~5")
    @Max(value = 5, message = "身份只能为 1~5")
    private Integer memberRole;

    /** 状态（可空，不改则不传）：1在册 2已退出（置 2 时回填退出日期） */
    /** 状态编码，按当前业务字典取值 */
    @Min(value = 1, message = "状态只能为 1~2")
    @Max(value = 2, message = "状态只能为 1~2")
    private Integer status;

    /** 备注（可空，≤255 字） */
    /** 备注 */
    @Size(max = 255, message = "备注最长 255 字")
    private String remark;
}
