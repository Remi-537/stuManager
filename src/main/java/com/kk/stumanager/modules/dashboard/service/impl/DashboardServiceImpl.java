package com.kk.stumanager.modules.dashboard.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.modules.dashboard.mapper.DashboardMapper;
import com.kk.stumanager.modules.dashboard.service.DashboardService;
import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import com.kk.stumanager.modules.dashboard.vo.TodoCountVO;
import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.service.NoticeService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 仪表盘业务层实现（第 44 课⑦，第 51 课改版）。
 *
 * 【口径】数字卡是**全校全局口径**：同一时刻任何角色看到的都是同一组数字，
 * 因此前端必须把口径写清楚，不能让人误读成"我能管的范围"。
 * "待办"按登录人角色切换：辅导员=本班待我批、书记/院长=本院待书记批、
 * 学生/学生管理员=我进行中的申请、admin=全部。跨模块数字直查聚合 SQL（只读，见 DashboardMapper 注释）。
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final DashboardMapper dashboardMapper;
    private final SysUserService sysUserService;
    private final StuStudentService stuStudentService;
    private final NoticeService noticeService;

    /** 请假/组织待办的口径分类：一次登录只算一次，两个统计共用 */
    private static final String KIND_ADMIN = "admin";
    private static final String KIND_COLLEGE = "college";
    private static final String KIND_COUNSELOR = "counselor";
    private static final String KIND_STUDENT = "student";

    @Override
    public DashboardVO summary() {
        DashboardVO vo = new DashboardVO();
        vo.setPartyMemberCount(dashboardMapper.countPartyMembers());
        vo.setLeagueMemberCount(dashboardMapper.countLeagueMembers());
        vo.setStudentCount(dashboardMapper.countStudents());
        vo.setTeacherCount(dashboardMapper.countTeachers());
        vo.setStudentGenderStats(dashboardMapper.countStudentsByGender());
        vo.setPartyBranchStats(dashboardMapper.countPartyMembersByBranch());

        // 最新公告：复用公告服务的可见性口径（学院过滤、只看已发布），取前 5 条
        NoticeQuery nq = new NoticeQuery();
        nq.setStatus(1);
        nq.setPageNum(1);
        nq.setPageSize(5);
        vo.setLatestNotices(noticeService.page(nq).getRecords());
        return vo;
    }

    @Override
    public TodoCountVO todoCount() {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        String kind = resolveKind(roles);
        Long collegeId = sysUserService.findById(userId).getCollegeId();
        Long collegeParam = collegeId == null ? -1L : collegeId;   // null 一律收敛成 -1：查不到任何范围，绝不放开成全量

        TodoCountVO vo = new TodoCountVO();
        // 学生口径需要本人的学生档案 id；无档案（如未建档的教师/管理员）用 -1 → 结果 0 而不是全量
        Long studentId = -1L;
        if (KIND_STUDENT.equals(kind)) {
            StuStudent self = stuStudentService.findByUserId(userId);
            studentId = self == null ? -1L : self.getId();
        }
        long leave = dashboardMapper.countLeaveTodo(kind, userId, collegeParam, studentId);

        // 组织待办：只有本院审批角色与 admin 有，其他角色直接给 0（不打库，语义见 countOrgTodo 注释）
        long org = KIND_COLLEGE.equals(kind) ? dashboardMapper.countOrgTodo(KIND_COLLEGE, collegeParam)
                : KIND_ADMIN.equals(kind) ? dashboardMapper.countOrgTodo(KIND_ADMIN, collegeParam) : 0L;

        vo.setLeaveTodo(leave);
        vo.setOrgTodo(org);
        vo.setTotal(leave + org);
        return vo;
    }

    /** 角色 → 统计口径分类（admin 优先，其次院级，其次辅导员，其余按本人处理） */
    private String resolveKind(List<String> roles) {
        if (roles.contains(KIND_ADMIN)) {
            return KIND_ADMIN;
        }
        if (roles.contains("secretary") || roles.contains("dean")) {
            return KIND_COLLEGE;
        }
        if (roles.contains(KIND_COUNSELOR)) {
            return KIND_COUNSELOR;
        }
        return KIND_STUDENT;
    }
}
