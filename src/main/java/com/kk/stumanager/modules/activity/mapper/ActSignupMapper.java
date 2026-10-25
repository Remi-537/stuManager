package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.dto.SignupQuery;
import com.kk.stumanager.modules.activity.entity.ActSignup;
import com.kk.stumanager.modules.activity.vo.PuPendingVO;
import com.kk.stumanager.modules.activity.vo.SignupVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动报名数据访问层（手写 SQL）。SQL 在 resources/mapper/activity/ActSignupMapper.xml。
 *
 * 【注意】报名表有唯一键 uk_activity_student(activity_id, student_id)：
 * insert 在并发重复报名时会抛 DuplicateKeyException，由 Service 翻译成业务 400。
 */
@Mapper
public interface ActSignupMapper {

    /** 新增报名（撞唯一键会抛 DuplicateKeyException，Service 负责翻译） */
    int insert(ActSignup signup);

    /** 按"活动 + 学生"查报名记录（含已取消，用 status 区分；无记录返回 null） */
    ActSignup findByActivityAndStudent(@Param("activityId") Long activityId, @Param("studentId") Long studentId);

    /** 报名复籍专用：包含软删历史，锁定同一活动同一学生的唯一关系。 */
    ActSignup findHistoryForUpdate(@Param("activityId") Long activityId, @Param("studentId") Long studentId);

    /** 复用已删除或已取消的报名行，清理当前报名轮次的签到快照。 */
    int revive(@Param("id") Long id, @Param("puRoleId") Long puRoleId);
    int hardDeleteByActivity(@Param("activityId") Long activityId);

    /** 改报名状态（取消/恢复/签到）：同时维护 cancel_time（取消时写当前时间，否则置 null） */
    int updateStatus(ActSignup signup);

    /**
     * 改报名状态（CAS，第 36 课）：只有当前状态落在 fromStatuses 内才生效。
     *
     * @return 影响行数；0 = 状态已被并发改变（重复取消 / 重复恢复）。
     *         调用方**必须**据此决定是否维护名额计数，否则计数会漂移：
     *         两个并发取消各减一次（计数低于实际在册）、两个并发恢复各加一次（一个座位计两人）。
     */
    int updateStatusCas(@Param("id") Long id,
                        @Param("fromStatuses") List<Integer> fromStatuses,
                        @Param("toStatus") Integer toStatus,
                        @Param("cancelTime") LocalDateTime cancelTime);

    /** 某活动的报名名单分页（联表带学号/姓名/班级） */
    List<SignupVO> findByActivity(SignupQuery query);

    /** 某活动名单总数 */
    long findCountByActivity(SignupQuery query);

    /**
     * 某活动"有效报名（已报名/已签到）"学生的登录账号 ID 列表（H-18：活动取消通知收件人）。
     * 只取有登录账号且未软删的档案——无账号的学生发不了站内信，直接不收进来。
     */
    List<Long> findActiveStudentUserIdsByActivity(@Param("activityId") Long activityId);

    // ===== 第 60 课：签到 / 签退 / PU 快照 =====

    /** 签到：status→3，写签到时间与方式（CAS：仅在已报名态生效，防重复签到） */
    int updateCheckin(@Param("id") Long id,
                      @Param("checkinTime") java.time.LocalDateTime checkinTime,
                      @Param("checkinType") Integer checkinType);

    /** 签退：status→4，写签退时间与方式（CAS：仅在已签到态生效） */
    int updateCheckout(@Param("id") Long id,
                       @Param("checkoutTime") java.time.LocalDateTime checkoutTime,
                       @Param("checkoutType") Integer checkoutType);

    /** PU 计分快照（按报名所选档位定格） */
    int updatePuSnapshot(@Param("id") Long id, @Param("puScore") java.math.BigDecimal puScore);

    /**
     * 写入报名所选档位（第 60 课）。
     *
     * 取消后重新报名允许换身份（比如先报"观众"后改"参赛者"），因此复报路径也要调它；
     * 报名一旦签到，档位就随流水快照定格，不能再改（改分只影响之后的签到）。
     */
    int updatePuRole(@Param("id") Long id, @Param("puRoleId") Long puRoleId);

    /**
     * 身份改名派生时迁移本活动的报名指向（全局模板 → 活动专属身份）。
     *
     * 只改本活动的行：其他活动复用同一全局模板，不能跟着变；
     * 报名已定格的 pu_score 不动，只换"身份展示口径"。
     */
    int reassignPuRole(@Param("activityId") Long activityId,
                       @Param("fromRoleId") Long fromRoleId,
                       @Param("toRoleId") Long toRoleId);

    /**
     * 只更新备注（教师补签留痕用）。
     *
     * <p>为什么不复用 updateStatus？那个方法会一并写 status —— 补签刚把状态改成"已签到"，
     * 再拿方法开始前读到的旧实体回写，会把状态**改回上一档**（典型的"读-改-写"事故）。
     */
    int updateRemark(@Param("id") Long id, @Param("remark") String remark);

    /**
     * 活动 PU 发放名单（第 60 课）：已签到/已签退的报名行 + 学生信息 + 所选档位 + 流水发放状态。
     *
     * 为什么以 act_signup 为驱动表而不是 act_pu_ledger？因为"该生签到了但还没签退"这种情况
     * **没有流水**，却必须出现在名单里并标明"不可发放：未签退"——否则组织者会以为漏了人。
     */
    List<PuPendingVO> findPuPendingByActivity(@Param("activityId") Long activityId);

    /** 该生在该活动的有效报名（未取消）；无则 null */
    ActSignup findActiveByActivityAndStudent(@Param("activityId") Long activityId,
                                             @Param("studentId") Long studentId);

    /**
     * 按主键查报名行（含已取消/已软删，调用方自行判断）。
     *
     * <p>教师补签必须按"报名行 ID"定位：同一学生对同一活动只有一行，
     * 靠它才能校验"这一行确实属于这个活动"，避免拿别活动的报名行来补签。
     */
    ActSignup findByIdAny(@Param("id") Long id);

    /**
     * 活动内该档位的**生效 PU 分值**：活动覆盖值 → 档位默认值 → 活动兜底单值，逐级回落。
     * 返回 null 表示该活动该档位不计分。
     */
    java.math.BigDecimal findEffectivePuScore(@Param("activityId") Long activityId,
                                              @Param("puRoleId") Long puRoleId);

    /**
     * 指定学生指定学年已完成签到/签退的活动次数（跨模块资格校验入口：评奖活动经历）。
     *
     * @param studentId    学生档案 ID
     * @param academicYear 活动所属学年
     * @param category     活动类别（可空 = 不限）
     * @return 次数
     */
    int countCheckinByYearAndCategory(@Param("studentId") Long studentId,
                                      @Param("academicYear") String academicYear,
                                      @Param("category") Integer category);
}
