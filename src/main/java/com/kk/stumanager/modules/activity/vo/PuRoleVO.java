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
    /** 记录ID */
    private Long id;

    /** 角色编码（如 audience） */
    /** 业务字段：roleCode */
    private String roleCode;

    /** 角色名称（如 观众） */
    /** 业务字段：roleName */
    private String roleName;

    /** 默认 PU 分值 */
    /** 业务字段：defaultPu */
    private BigDecimal defaultPu;

    /** 显示排序 */
    /** 显示顺序 */
    private Integer sort;

    /** 状态：0启用 1停用 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（如"启用"/"停用"） */
    /** 状态文案 */
    private String statusText;

    /** 备注 */
    /** 备注 */
    private String remark;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
