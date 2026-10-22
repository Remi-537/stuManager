package com.kk.stumanager.modules.dashboard.vo;

import lombok.Data;

/**
 * 顶栏「我的待办」角标数量
 *
 * 与登录人角色强相关：辅导员=本班待我批、书记/院长=本院待书记批、
 * 学生=本人进行中的申请、admin=全部待批；无审批职责者为 0。
 */
@Data
public class TodoCountVO {

    /** 请假待办数（按登录人角色口径） */
    /** 业务字段：leaveTodo */
    private Long leaveTodo;

    /** 组织待办数（成立/解散 + 入社/任职；仅院长/书记/admin 统计，其余恒为 0） */
    /** 业务字段：orgTodo */
    private Long orgTodo;

    /** 角标展示总数 = leaveTodo + orgTodo（前端不做加法，避免两处口径算出两个数） */
    /** 总记录数 */
    private Long total;
}
