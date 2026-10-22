package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.entity.AssessRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 测评打分记录数据访问层（手写 SQL）。SQL 在 resources/mapper/assess/AssessRecordMapper.xml。
 * upsert 三段式：findByUnique 判重 → 有 updateScore / 无 insert（MyBatis 无
 * ON DUPLICATE KEY 的等价写法；唯一键 uk_score 兜底并发双插）。
 * findByScheme 是计算的数据源（一次取全方案打分，内存按 学生×指标 分组）。
 */
@Mapper
public interface AssessRecordMapper {

    int insert(AssessRecord record);
    int hardDeleteBySchemeId(@Param("schemeId") Long schemeId);

    /** 唯一键查询（scheme+student+indicator+scorerType）——upsert 判重 */
    AssessRecord findByUnique(@Param("schemeId") Long schemeId,
                              @Param("studentId") Long studentId,
                              @Param("indicatorId") Long indicatorId,
                              @Param("scorerType") Integer scorerType);

    /** 改分（窗口期内重评；锁定由 Service 校验拦截） */
    int updateScore(@Param("id") Long id,
                    @Param("score") java.math.BigDecimal score,
                    @Param("remark") String remark);

    /** 某方案+某学生的全部打分（打分面板回显） */
    List<AssessRecord> findBySchemeAndStudent(@Param("schemeId") Long schemeId,
                                              @Param("studentId") Long studentId);

    /** 某方案的全部打分（计算用；一次全取内存分组，避免 N+1） */
    List<AssessRecord> findByScheme(@Param("schemeId") Long schemeId);

    /**
     * 打分 upsert（第 36 课）：靠 uk_score(scheme_id, student_id, indicator_id, scorer_type)
     * 把"查重 + 写入"压成一条 SQL——导入 5000 行从 3N 次往返降到 N 次。
     *
     * 冲突时只更新 score/remark（其余列保持原值）。
     */
    int upsertScore(AssessRecord record);

    /**
     * 按学号批量取"学号 → 档案"投影（第 36 课：消除导入循环里的逐行查学生）。
     *
     * @param studentNos 学号（= sys_user.username）集合，调用方保证非空且已去重
     */
    List<com.kk.stumanager.modules.assess.vo.AssessImportStudent> findStudentsByNos(
            @Param("studentNos") List<String> studentNos);
}
