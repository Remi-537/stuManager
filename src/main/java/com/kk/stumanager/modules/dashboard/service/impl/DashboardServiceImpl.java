package com.kk.stumanager.modules.dashboard.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.cache.RedisCacheStore;
import com.kk.stumanager.modules.dashboard.mapper.DashboardMapper;
import com.kk.stumanager.modules.dashboard.service.DashboardService;
import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import com.kk.stumanager.modules.dashboard.vo.TodoCountVO;
import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.service.NoticeService;
import com.kk.stumanager.modules.leave.service.LeaveFlowLevelService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * 仪表盘业务层实现（第 44 课⑦，第 51 课改版）。
 *
 * 【口径】数字卡与图表按**登录人所属学院**统计，本院所有成员（学生/教师/管理员）看到的都是同一组本院数字；
 * admin 不设学院限制，看全校口径。学生账号的 sys_user.college_id 为空时回退到"档案→班级→学院"。
 * 因此前端必须把口径写清楚，不能让人误读成"我能管的范围"。
 * "待办"按登录人角色切换：辅导员=本班中由辅导员级别负责的单、书记/院长=本院中由院级级别负责的单、
 * 学生/学生管理员=我进行中的申请、admin=全部进行中。
 * 第 57 课起层级可配 ⇒ "第几级归谁"由 leave_flow_level 决定，这里按配置翻译成级别集合后再打库。
 * 跨模块数字直查聚合 SQL（只读，见 DashboardMapper 注释）。
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final DashboardMapper dashboardMapper;
    private final SysUserService sysUserService;
    private final StuStudentService stuStudentService;
    private final NoticeService noticeService;
    private final LeaveFlowLevelService leaveFlowLevelService;
    private final RedisCacheStore cacheStore;

    /** 请假/组织待办的口径分类：一次登录只算一次，两个统计共用 */
    private static final String KIND_ADMIN = "admin";
    private static final String KIND_COLLEGE = "college";
    private static final String KIND_COUNSELOR = "counselor";
    private static final String KIND_STUDENT = "student";

    /** 仪表盘统计缓存键前缀与 TTL（P1-2，第 79 课） */
    private static final String DASHBOARD_SUMMARY_PREFIX = "cache:dashboard:summary:";
    private static final Duration SUMMARY_TTL = Duration.ofSeconds(60);

    @Override
    public DashboardVO summary() {
        Long collegeId = summaryCollegeScope(StpUtil.getLoginIdAsLong());
        // P1-2：数字口径是「按学院」（同院所有人看到同一组数字），按学院维度缓存统计部分，
        // 几百人同时刷首页只回源一次；统计允许最长 60 秒陈旧（方案确认口径）。
        // 注意：latestNotices 不进缓存——公告可见范围只认 sys_user.college_id，
        // 而统计口径会回退「档案→班级→学院」，学生档案回退场景下两者可能不同，缓存整份 VO 会串数据。
        String cacheKey = DASHBOARD_SUMMARY_PREFIX + (collegeId == null ? "all" : collegeId);
        DashboardVO vo = cacheStore.get(cacheKey, DashboardVO.class);
        if (vo == null) {
            vo = new DashboardVO();
            vo.setPartyMemberCount(dashboardMapper.countPartyMembers(collegeId));
            vo.setStudentCount(dashboardMapper.countStudents(collegeId));
            vo.setTeacherCount(dashboardMapper.countTeachers(collegeId));
            vo.setStudentGenderStats(dashboardMapper.countStudentsByGender(collegeId));
            vo.setPartyBranchStats(dashboardMapper.countPartyMembersByBranch(collegeId));
            cacheStore.put(cacheKey, vo, SUMMARY_TTL);
        }
        vo.setLatestNotices(latestNotices());
        return vo;
    }

    /** 最新公告：复用公告服务的可见性口径（学院过滤、只看已发布），取前 5 条（始终实时） */
    private List<com.kk.stumanager.modules.notice.vo.NoticeVO> latestNotices() {
        NoticeQuery nq = new NoticeQuery();
        nq.setStatus(1);
        nq.setPageNum(1);
        nq.setPageSize(5);
        return noticeService.page(nq).getRecords();
    }

    /**
     * 汇总统计范围：admin 全校（null）；其他账号限本人学院。
     * 学生账号的 sys_user.college_id 缺失时回退到"档案→班级→学院"；
     * 仍拿不到落 -1（空范围恒不匹配，踩坑 #22）。
     */
    private Long summaryCollegeScope(Long userId) {
        if (sysUserService.findRoleCodes(userId).contains(KIND_ADMIN)) {
            return null;
        }
        Long collegeId = sysUserService.findById(userId).getCollegeId();
        if (collegeId == null) {
            collegeId = dashboardMapper.findCollegeIdByStudentUserId(userId);
        }
        return collegeId == null ? -1L : collegeId;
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
        // 第 57 课：层级可配 ⇒ "哪几级归辅导员/院领导"必须按配置算；空范围传 [-1]（不是不传）
        List<Integer> counselorLevels = levelScope(leaveFlowLevelService.levelNosForRoles(List.of("counselor")));
        List<Integer> collegeLevels = levelScope(
                leaveFlowLevelService.levelNosForRoles(List.of("dean", "secretary")));
        long leave = dashboardMapper.countLeaveTodo(kind, userId, collegeParam, studentId,
                counselorLevels, collegeLevels);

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

    /**
     * 级别范围收敛：空集合传 [-1]（恒不匹配）。
     *
     * 【为什么不能传空】SQL 里 `IN ()` 是非法语句；而"不过滤"会让空范围变成全范围（踩坑 #22）。
     * 语义上"没有任何级别归这个角色"就等于"待办数 0"，用 [-1] 表达得最准确。
     */
    private List<Integer> levelScope(List<Integer> levels) {
        return (levels == null || levels.isEmpty()) ? List.of(-1) : levels;
    }
}
