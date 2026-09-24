package com.kk.stumanager.modules.activity.service;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.mapper.ActActivityMapper;
import com.kk.stumanager.modules.org.service.OrgService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 活动域的数据范围闸（第 60 课）。
 *
 * 【为什么要单独抽一个类】签到码、补签、PU 发放、学生 PU 明细四处都要做同一套判定，
 * 复制四份的后果是"改了一处忘了另一处"——权限漏洞往往就是这么来的。
 * 这里集中三件事：
 *   ① 管理闸：谁可以对这个活动做管理动作（生成码/补签/确认发放）；
 *   ② 院级闸：非 admin 一律收进本院（越权与"不存在"同返 404，防 ID 探测）；
 *   ③ 学生范围闸：教师查某个学生的 PU 明细时的可见性。
 *
 * 【与 ActivityServiceImpl 的关系】那边的同名判定是历史代码，行为口径与本类一致；
 * 本类是新代码的统一入口，后续重构时把那边也切过来即可。
 */
@Component
public class ActivityAccessGuard {

    /** 教师侧角色：管理岗，不受"发布人"限制（admin 只做系统兜底，数据范围仍按院级闸） */
    private static final List<String> TEACHER_SIDE_ROLES = List.of("admin", "dean", "secretary", "counselor");

    /** 院级教师角色（按 sys_user.college_id 收口） */
    private static final List<String> COLLEGE_ROLES = List.of("dean", "secretary");

    /** 空数据范围哨兵值：拿不到学院时落这里，任何真实 college_id 都不等于它（空 ≠ 全量，踩坑 #22） */
    private static final long EMPTY_SCOPE = -1L;

    private final ActActivityMapper activityMapper;
    private final SysUserService sysUserService;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final OrgService orgService;

    public ActivityAccessGuard(ActActivityMapper activityMapper,
                               SysUserService sysUserService,
                               StuStudentService stuStudentService,
                               EduClassService eduClassService,
                               OrgService orgService) {
        this.activityMapper = activityMapper;
        this.sysUserService = sysUserService;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.orgService = orgService;
    }

    /**
     * 取活动实体并做"存在性 + 未取消"校验。
     *
     * @param activityId 活动 ID
     * @return 活动实体（含 org_unit_id / pu_score / need_checkout 等第 60 课字段）
     */
    public ActActivity requireActivity(Long activityId) {
        ActActivity activity = activityId == null ? null : activityMapper.findByIdAny(activityId);
        if (activity == null || Integer.valueOf(1).equals(activity.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + activityId);
        }
        return activity;
    }

    /**
     * 管理闸：生成签到码 / 补签 / 确认发放 PU 的准入。
     *
     * <p>放行条件（自上而下）：
     * ① admin：系统兜底，全量；
     * ② dean/secretary/counselor：管理岗教师，但**必须过院级闸**（只能管本院活动）；
     * ③ 活动发布人本人：student_admin（学生管理岗，活动主办方）直接放行；
     *    club_leader（社团/学生会负责人）**限本组织**——活动必须绑定其负责的 org_unit，
     *    否则按"活动不存在"处理（404 防探测）。
     *
     * @param activity 已取出的活动实体
     */
    public void assertCanManage(ActActivity activity) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);

        if (roles.contains("admin")) {
            return;
        }
        if (roles.stream().anyMatch(TEACHER_SIDE_ROLES::contains)) {
            // 教师侧也要过院级闸：功能权限过了 ≠ 能动别院的数据（踩坑 #22）
            assertCollegeScope(uid, activity.getId(), activity.getCollegeId());
            return;
        }
        if (uid.equals(activity.getPublisherId())) {
            if (roles.contains("student_admin")) {
                return;
            }
            // club_leader：绑定了本组织且本人是该组织负责人/副职/团委副书记才放行
            if (orgService.isMyManagedUnit(activity.getOrgUnitId())) {
                return;
            }
        }
        throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + activity.getId());
    }

    /**
     * 院级闸：非 admin 要求"活动主办学院 = 操作人学院"。
     *
     * <p>不一致返回 404 而不是 403——与"活动不存在"同口径，别让外人通过状态码探测别院有没有这场活动。
     *
     * @param userId           操作人（sys_user.id）
     * @param activityId       活动 ID（用于报错文案）
     * @param activityCollegeId 活动主办学院
     */
    public void assertCollegeScope(Long userId, Long activityId, Long activityCollegeId) {
        if (sysUserService.findRoleCodes(userId).contains("admin")) {
            return;
        }
        if (!resolveCollegeOf(userId).equals(activityCollegeId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + activityId);
        }
    }

    /**
     * 推出操作人所属学院。
     *
     * <p>学生 / 学生管理员：本人档案所在班级的学院（stu_student → edu_class.college_id，班级链是"学籍真相"）；
     * 教师岗（无学生档案）：sys_user.college_id；两边都拿不到 → -1（恒不匹配，绝不退化成"全量"）。
     *
     * @param userId 操作人账号 ID
     * @return 学院 ID；未归属返回 -1
     */
    public Long resolveCollegeOf(Long userId) {
        StuStudent stu = stuStudentService.findByUserId(userId);
        if (stu != null && stu.getClassId() != null) {
            EduClassVO clazz = eduClassService.findById(stu.getClassId());
            if (clazz != null && clazz.getCollegeId() != null) {
                return clazz.getCollegeId();
            }
        }
        SysUser me = sysUserService.findById(userId);
        if (me != null && me.getCollegeId() != null) {
            return me.getCollegeId();
        }
        return EMPTY_SCOPE;
    }

    /**
     * 取当前登录人的学生档案（无档案即非学生，抛 403）。
     *
     * @return 学生档案（含 id / classId，全项目口径是 stu_student.id 而不是 sys_user.id）
     */
    public StuStudent requireCurrentStudent() {
        StuStudent stu = findStudentByUserId(StpUtil.getLoginIdAsLong());
        if (stu == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生本人可执行该操作");
        }
        return stu;
    }

    /**
     * 按登录账号 ID 取学生档案；教师/管理岗没有档案时返回 null。
     *
     * <p>给"教师也要能生成签到码"这类场景用：拿不到档案不是错误，只是说明他不是学生。
     *
     * @param userId 登录账号 ID（sys_user.id）
     * @return 学生档案；无档案返回 null
     */
    public StuStudent findStudentByUserId(Long userId) {
        return userId == null ? null : stuStudentService.findByUserId(userId);
    }

    /**
     * 学生范围闸：教师查看某个学生 PU 明细时的可见性。
     *
     * <p>admin 全量；dean/secretary 限本院；counselor 限本班；其余角色一律按"学生不存在"处理（404 防探测）。
     *
     * @param studentId 学生档案 ID（stu_student.id）
     */
    public void assertStudentInScope(Long studentId) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (roles.contains("admin")) {
            return;
        }
        StuStudent stu = stuStudentService.findByIdAny(studentId);
        if (stu == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + studentId);
        }
        // 学生本人看自己：放行（学生端"我的 PU"与教师端明细共用同一段可见性逻辑）
        if (uid.equals(stu.getUserId())) {
            return;
        }
        if (roles.stream().anyMatch(COLLEGE_ROLES::contains)) {
            EduClassVO clazz = stu.getClassId() == null ? null : eduClassService.findById(stu.getClassId());
            Long studentCollege = clazz == null ? null : clazz.getCollegeId();
            if (studentCollege != null && studentCollege.equals(resolveCollegeOf(uid))) {
                return;
            }
        }
        if (roles.contains("counselor")) {
            EduClassVO clazz = stu.getClassId() == null ? null : eduClassService.findById(stu.getClassId());
            if (clazz != null && uid.equals(clazz.getCounselorId())) {
                return;
            }
        }
        throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + studentId);
    }
}
