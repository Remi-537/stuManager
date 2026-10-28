package com.kk.stumanager.modules.activity.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.activity.dto.ActivityCreate;
import com.kk.stumanager.modules.activity.dto.ActivityQuery;
import com.kk.stumanager.modules.activity.dto.SignupQuery;
import com.kk.stumanager.modules.activity.vo.ActivityVO;
import com.kk.stumanager.modules.activity.vo.SignupVO;
import com.kk.stumanager.modules.activity.entity.ActActivity;

/**
 * 活动业务接口
 *
 * 三类角色三种视角（第 43 课起统一收口到"本院活动池"，admin 为系统兜底例外）：
 * - 管理者（admin / student_admin）：admin 看全校；学生管理员看本院全部状态（含草稿）；均可创建/发布/编辑/取消/删除/看名单
 * - 管理岗（dean / secretary / counselor）：只读浏览本院活动，看不到草稿与已取消
 * - 学生（student）：只看本院非草稿、非已取消的活动，可报名/取消/查看本人报名
 */
public interface ActivityService {

    /**
     * 创建活动（落库即"草稿"状态，学生看不到）。
     *
     * @param dto 创建入参
     * @return 新活动 ID
     */
    Long create(ActivityCreate dto);

    /**
     * 分页查询活动（按登录角色自动决定可见范围）。
     *
     * @param query 查询条件
     * @return 分页结果（含类别/状态文案与发布人姓名）
     */
    PageResult<ActivityVO> page(ActivityQuery query);

    /**
     * 查询活动详情（含"当前登录学生是否已报名"）。
     *
     * @param id 活动 ID
     * @return 活动详情
     */
    ActivityVO findById(Long id);

    /**
     * 发布活动（草稿 → 报名中）。
     *
     * @param id 活动 ID
     */
    void publish(Long id);

    /**
     * 编辑活动（仅草稿 / 报名中可改）。
     *
     * @param id  活动 ID
     * @param dto 编辑入参
     */
    void update(Long id, ActivityCreate dto);

    /**
     * 取消活动（任意非终态 → 已取消）。
     *
     * @param id 活动 ID
     */
    void cancel(Long id);

    /**
     * 逻辑删除活动（仅草稿可删；已发布的活动请用"取消"）。
     *
     * @param id 活动 ID
     */
    void delete(Long id);

    /**
     * 学生报名（含名额占用与重复报名校验）。
     *
     * @param activityId 活动 ID
     * @param puRoleId   参加身份档位（第 60 课；活动开放了档位时必填，否则 code=400）
     */
    void signup(Long activityId, Long puRoleId);

    /**
     * 学生取消报名（释放名额，活动开始后不可取消）。
     *
     * @param activityId 活动 ID
     */
    void cancelSignup(Long activityId);

    /**
     * 分页查询某活动的报名名单（管理者）。
     *
     * @param query 查询条件（activityId 必传）
     * @return 分页结果（含学号/姓名/班级/状态文案）
     */
    PageResult<SignupVO> signupPage(SignupQuery query);

    /**
     * 分页查询"我报名的活动"（学生本人）。
     *
     * @param query 查询条件
     * @return 分页结果（每行带本人报名状态）
     */
    PageResult<ActivityVO> mySignups(ActivityQuery query);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的活动管理记录 */
    PageResult<ActActivity> recycleActActivityPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreActActivity(Long id);

    /** 彻底删除回收站中的草稿活动及其报名/签到配置；有 PU 审计流水时拒绝清除。 */
    void hardDeleteRecycledActivity(Long id);

    /**
     * 指定学生指定学年已完成签到/签退的活动次数（跨模块资格校验入口：评奖活动经历）。
     *
     * @param studentId    学生档案 ID
     * @param academicYear 活动所属学年
     * @param category     活动类别（可空 = 不限）
     * @return 次数
     */
    int countCheckin(Long studentId, String academicYear, Integer category);

}
