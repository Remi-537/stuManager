package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.entity.ActPuLedger;
import com.kk.stumanager.modules.activity.vo.PuLedgerVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * PU 流水数据访问层。SQL 在 resources/mapper/activity/ActPuLedgerMapper.xml。
 *
 * 【只增不改】流水是审计事实源：撤销不删行、不改历史金额，而是插一条负值冲正。
 * 由于 act_pu_ledger 有唯一键 uk_source(source_type, source_id, student_id)，
 * 冲正行写入时把 source_id 置 NULL（MySQL 唯一键允许多个 NULL），靠 reverse_of 指回原记录。
 */
@Mapper
public interface ActPuLedgerMapper {

    int insert(ActPuLedger ledger);

    /** 按主键查（撤销前取原记录） */
    ActPuLedger findById(@Param("id") Long id);

    /**
     * 该来源下该学生的流水（唯一键 uk_source 的显式查询）。
     *
     * <p>为什么不直接 INSERT 再靠 DuplicateKey 兜底？因为"已计过分"和"计分被撤销过"要用**不同的文案**
     * 告知（前者幂等返回，后者必须让学生知道要人工恢复），靠异常统一翻译会丢掉这个区别。
     *
     * @return 流水（不存在返回 null）
     */
    ActPuLedger findBySource(@Param("sourceType") Integer sourceType,
                             @Param("sourceId") Long sourceId,
                             @Param("studentId") Long studentId);

    /** 审计流水数；活动存在流水时禁止从回收站彻底删除活动。 */
    long countActivitySource(@Param("activityId") Long activityId);

    /** 取消报名时删除尚未发放的待发放流水（已到账/已撤销流水保留审计）。 */
    int deletePendingBySource(@Param("sourceType") Integer sourceType,
                              @Param("sourceId") Long sourceId,
                              @Param("studentId") Long studentId);

    /** 已到账学年合计（评奖口径：只累加 status=1）；academicYear 为 null 时跨学年累计 */
    BigDecimal sumIssued(@Param("studentId") Long studentId, @Param("academicYear") String academicYear);

    /** 待发放学年合计（学生端单列展示；**不计入评奖资格**）；academicYear 为 null 时跨学年累计 */
    BigDecimal sumPending(@Param("studentId") Long studentId, @Param("academicYear") String academicYear);

    /** 学生某学年 PU 明细（联活动标题/档位名/发放人姓名；按发生日期倒序）；academicYear 为 null 时返回全部学年 */
    List<PuLedgerVO> findByStudent(@Param("studentId") Long studentId,
                                   @Param("academicYear") String academicYear);

    /** 学生有流水的学年列表（倒序；供“全部/分学年”切换） */
    List<String> findAcademicYears(@Param("studentId") Long studentId);

    /**
     * 批量发放（按活动 + 报名记录 ID 多选）。
     *
     * 多表 UPDATE 一次落库；`l.status = 0` 是 CAS 前置条件——
     * 两个组织者同时点"发放"时，只有一个请求能拿到行数，另一个拿到 0 行（已被发放），
     * 不会出现重复发放或覆盖彼此的发放人/时间。
     *
     * @return 实际发放的流水条数
     */
    int issueBySignupIds(@Param("activityId") Long activityId,
                         @Param("signupIds") List<Long> signupIds,
                         @Param("issueBy") Long issueBy,
                         @Param("issueTime") LocalDateTime issueTime,
                         @Param("issueRemark") String issueRemark,
                         @Param("mappingVersion") String mappingVersion);

    /** 一键发放本活动全部符合条件的待发放流水（status=0 → 1；同时写入类别/维度快照） */
    int issueAll(@Param("activityId") Long activityId,
                 @Param("issueBy") Long issueBy,
                 @Param("issueTime") LocalDateTime issueTime,
                 @Param("issueRemark") String issueRemark,
                 @Param("mappingVersion") String mappingVersion);

    /** 置为已撤销（CAS：仅 status=1 → 2，防止重复撤销同一笔） */
    int markRevoked(@Param("id") Long id);
}
