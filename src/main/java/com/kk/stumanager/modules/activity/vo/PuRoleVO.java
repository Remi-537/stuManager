package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PU 角色档位响应模型（第 60 课）。
 *
 * 管理端维护页与"报名选角色"下拉共用：**状态文案由后端枚举产出**（编码入库、文案出库），
 * 前端不写死 0/1 的中文映射。
 */
@Data
public class PuRoleVO {

    /** 主键 */
    private Long id;

    /** 角色编码（如 audience） */
    private String roleCode;

    /** 角色名称（如 观众） */
    private String roleName;

    /** 默认 PU 分值 */
    private BigDecimal defaultPu;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0启用 1停用 */
    private Integer status;

    /** 状态文案（如"启用"/"停用"） */
    private String statusText;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
