package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.dto.SignupQuery;
import com.kk.stumanager.modules.activity.entity.ActSignup;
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
}
