package com.kk.stumanager.modules.dashboard.vo;

import com.kk.stumanager.modules.notice.vo.NoticeVO;
import lombok.Data;

import java.util.List;

/**
 * 仪表盘汇总返回（第 44 课⑦）。一次请求给齐首页所有数字，避免前端发 N 个请求。
 */
@Data
public class DashboardVO {

    /** 在职教师数（院长/书记/辅导员，去重、不含停用） */
    private Long teacherCount;

    /** 在读学生数 */
    private Long studentCount;

    /** 社团数（正常状态） */
    private Long clubCount;

    /** 学生会数（顶层组织） */
    private Long studentUnionCount;

    /** 待办：请假审批数（按登录人角色口径） */
    private Long leaveTodo;

    /** 待办：组织申请数（成立/解散 + 入社/任职；无审批职责者为 0） */
    private Long orgTodo;

    /** 待办：我的未读消息数 */
    private Long unreadMessages;

    /** 最新公告（最多 5 条，已发布，按登录人可见范围） */
    private List<NoticeVO> latestNotices;
}
