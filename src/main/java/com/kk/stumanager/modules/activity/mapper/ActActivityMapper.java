package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.dto.ActivityQuery;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.vo.ActivityVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 活动数据访问层（手写 SQL）。SQL 在 resources/mapper/activity/ActActivityMapper.xml。
 *
 * 【本 Mapper 的两个特殊方法，是本课重点】
 *   increaseSignupCountIfAvailable / decreaseSignupCount：把"容量判断 + 计数维护"压进一条 UPDATE，
 *   靠数据库的行锁保证原子性——避免"先查再改"的并发漏洞（详见 Service 注释）。
 */
@Mapper
public interface ActActivityMapper {

    /** 新增活动（useGeneratedKeys 回填主键；college_id 由 Service 解析发布者学院后写入，见 ActivityServiceImpl） */
    int insert(ActActivity activity);

    /** 分页查询（标题模糊 + 类别/状态/学院范围过滤 + 联表带发布人姓名与学院名；学生的"只看已发布"由 studentVisibleOnly 控制） */
    List<ActivityVO> findByQuery(ActivityQuery query);

    /** 同条件统计总数（条件必须与 findByQuery 完全一致，否则 total 对不上；学院过滤与列表共用同一份 where 片段） */
    long findCountByQuery(ActivityQuery query);

    /** 按主键查询（联表带发布人姓名与学院名，只查未删除），详情/列表共用；跨院可见性由 Service 断言 */
    ActivityVO findById(Long id);

    /** 不限删除状态查实体（状态机推进、编辑前校验用；不要用 VO 做逻辑判断；含 college_id 供院级复核） */
    ActActivity findByIdAny(Long id);

    /** 编辑可改字段（status 不在其列——状态只能走状态机） */
    int update(ActActivity activity);

    /**
     * 收窄名额（CAS，H-19）：仅当"不限名额（capacity=0）或已报人数 &lt;= 新名额"时才写入。
     * 把"判断 + 写入"压进一条 UPDATE，避免"先读 signup_count 再改容量"的 TOCTOU。
     *
     * @return 1 = 写入成功；0 = 已报名人数已超过新名额（Service 据此抛 400）
     */
    int updateCapacityIf(@Param("id") Long id, @Param("capacity") Integer capacity);

    /** 状态推进（合法转移由 Service 用 ActActivityStatus 校验后再调用） */
    int updateStatus(Long id, Integer status);

    /** 状态推进（CAS：仅当前状态 = fromStatus 时生效；返回 0 = 已被并发处理，M-16） */
    int updateStatusIf(@Param("id") Long id, @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus);

    /**
     * 占用一个名额（原子）：仅当"不限名额 或 已报人数 &lt; 名额上限"时才 +1。
     *
     * @param id 活动 ID
     * @return 1 = 占位成功；0 = 名额已满（Service 据此抛 400）
     */
    int increaseSignupCountIfAvailable(Long id);

    /**
     * 释放一个名额（原子）：仅当 signup_count &gt; 0 时 -1，防止计数被减成负数。
     *
     * @param id 活动 ID
     * @return 1 = 释放成功；0 = 计数本来就是 0（数据异常，记日志即可）
     */
    int decreaseSignupCount(Long id);

    /** 逻辑删除（仅草稿活动允许，由 Service 校验） */
    int softDeleteById(Long id);
    int hardDeleteById(@Param("id") Long id);

    /** "我的报名"分页：按学生档案 ID 关联 act_signup 过滤；学院范围条件与总数查询成对维护（第 43 课） */
    List<ActivityVO> findBySignupStudent(ActivityQuery query);

    /** "我的报名"总数（条件必须与 findBySignupStudent 完全一致，含学院过滤） */
    long findCountBySignupStudent(ActivityQuery query);

    /** 查某学生对某活动的报名状态码（无记录返回 null）——Service 组装 signedUp 用 */
    Integer findMySignupStatus(@Param("activityId") Long activityId, @Param("studentId") Long studentId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<ActActivity> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
