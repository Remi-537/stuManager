package com.kk.stumanager.modules.party.mapper;

import com.kk.stumanager.modules.party.entity.PartyDevMaterial;
import com.kk.stumanager.modules.party.vo.PartyMaterialVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发展材料数据访问层（手写 SQL）。SQL 在 resources/mapper/party/PartyDevMaterialMapper.xml。
 * 软删语义：材料"删除"只置 deleted=1，审核痕迹留在库里可追溯。
 */
@Mapper
public interface PartyDevMaterialMapper {

    /** 新增材料（useGeneratedKeys 回填主键；审核态由 XML 固定为 0 待审） */
    int insert(PartyDevMaterial material);

    /** 不限删除状态按 ID 查（编辑/删除/审核前先验存在性与归属） */
    PartyDevMaterial findByIdAny(@Param("id") Long id);

    /** 某批档案的全部未删材料（详情矩阵与分页进度批量取数，按 id 正序） */
    List<PartyDevMaterial> findActiveByProfileIds(@Param("profileIds") List<Long> profileIds);

    /** 单档案未删材料的响应模型（LEFT JOIN sys_user 翻译上传人/审核人姓名；上传时间=建行时间） */
    List<PartyMaterialVO> findVOsByProfile(@Param("profileId") Long profileId);

    /** 某档案某步骤的未删材料数（每步 ≤9 张上限闸） */
    int countActiveByProfileStep(@Param("profileId") Long profileId, @Param("stepId") Integer stepId);

    /**
     * 同档案同步骤是否已有相同图片地址的未删材料（查重闸）。
     * excludeId：编辑改标题时把"自己"排除在外，避免旧图撞新记录。
     */
    int existsActiveByStepUrl(@Param("profileId") Long profileId,
                              @Param("stepId") Integer stepId,
                              @Param("imageUrl") String imageUrl,
                              @Param("excludeId") Long excludeId);

    /**
     * 换图/改标题（动态 SET：只改传了的字段）。
     * 传了新图时审核字段整体重置回"待审核"——旧图的意见/痕迹不再对得上新图。
     *
     * @param guardPassed M-07 版本守卫：true（学生路径）时 SQL 附 AND audit_status&lt;&gt;1，
     *                    堵住"读到未审→教师刚好审过→学生换图"的 TOCTOU；教师传 false 保留历史纠正能力。
     */
    int updateContent(@Param("id") Long id,
                      @Param("imageUrl") String imageUrl,
                      @Param("title") String title,
                      @Param("guardPassed") boolean guardPassed);

    /**
     * 写审核结果：状态/意见/审核人/时间全量覆盖（重审=最近一次说了算）。
     * H-07 版本 CAS：expectedImageUrl 为教师审读时的 image_url，非 null 时 SQL 附
     * AND image_url = expectedImageUrl；审读期间学生换图 → 影响 0 行 → Service 抛 400。
     */
    int updateAudit(@Param("id") Long id,
                    @Param("auditStatus") Integer auditStatus,
                    @Param("auditOpinion") String auditOpinion,
                    @Param("auditBy") Long auditBy,
                    @Param("auditTime") LocalDateTime auditTime,
                    @Param("expectedImageUrl") String expectedImageUrl);

    /** 逻辑删除 */
    int softDelete(@Param("id") Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<PartyDevMaterial> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}