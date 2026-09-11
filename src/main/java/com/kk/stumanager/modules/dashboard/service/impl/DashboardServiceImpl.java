package com.kk.stumanager.modules.dashboard.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.modules.dashboard.mapper.DashboardMapper;
import com.kk.stumanager.modules.dashboard.service.DashboardService;
import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.service.NoticeService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 仪表盘业务层实现（第 44 课⑦）。
 *
 * 【口径】"待办"按登录人角色切换：辅导员=本班待我批、书记/院长=本院待书记批、
 * 学生/学生管理员=我进行中的申请、admin=全部。跨模块数字直查聚合 SQL（只读，见 DashboardMapper 注释）。
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final DashboardMapper dashboardMapper;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;
    private final StuStudentService stuStudentService;
    private final NoticeService noticeService;

    @Override
    public DashboardVO summary() {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);

        DashboardVO vo = new DashboardVO();
        vo.setTeacherCount(dashboardMapper.countTeachers());
        vo.setStudentCount(dashboardMapper.countStudents());
        vo.setClubCount(dashboardMapper.countClubs());
        vo.setStudentUnionCount(dashboardMapper.countUnions());
        vo.setUnreadMessages(sysMessageService.unreadCount());

        // 待办-请假：按角色口径
        Long collegeId = sysUserService.findById(userId).getCollegeId();
        String leaveKind;
        Long studentId = null;
        if (roles.contains("admin")) {
            leaveKind = "admin";
        } else if (roles.contains("secretary") || roles.contains("dean")) {
            leaveKind = "college";
        } else if (roles.contains("counselor")) {
            leaveKind = "counselor";
        } else {
            leaveKind = "student";
            StuStudent self = stuStudentService.findByUserId(userId);
            studentId = self == null ? -1L : self.getId();
        }
        vo.setLeaveTodo(dashboardMapper.countLeaveTodo(leaveKind, userId,
                collegeId == null ? -1L : collegeId, studentId));

        // 待办-组织申请：只有本院审批角色与 admin 有
        String orgKind = ("college".equals(leaveKind)) ? "college" : ("admin".equals(leaveKind) ? "admin" : "none");
        vo.setOrgTodo("none".equals(orgKind) ? 0L
                : dashboardMapper.countOrgTodo(orgKind, collegeId == null ? -1L : collegeId));

        // 最新公告：复用公告服务的可见性口径（学院过滤、只看已发布），取前 5 条
        NoticeQuery nq = new NoticeQuery();
        nq.setStatus(1);
        nq.setPageNum(1);
        nq.setPageSize(5);
        vo.setLatestNotices(noticeService.page(nq).getRecords());
        return vo;
    }
}
