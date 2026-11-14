package com.kk.stumanager.modules.pu.mapper;

import com.kk.stumanager.modules.pu.dto.PuCategoryMappingRow;
import com.kk.stumanager.modules.pu.dto.PuImportQuery;
import com.kk.stumanager.modules.pu.entity.PuImport;
import com.kk.stumanager.modules.pu.vo.PuImportVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** PU 截图导入批次数据访问（XML：resources/mapper/pu/PuImportMapper.xml）。 */
@Mapper
public interface PuImportMapper {

    int insert(PuImport item);

    PuImport findById(@Param("id") Long id);

    PuImportVO findVOById(@Param("id") Long id);

    /** 学生本人某学年（可空=全部学年）的上传记录，倒序。 */
    List<PuImportVO> findMy(@Param("studentId") Long studentId,
                            @Param("academicYear") String academicYear);

    List<PuImportVO> findPage(PuImportQuery query);

    long countPage(PuImportQuery query);

    /** 该生该学年当前待处理记录（0/1/2），没有返回 null。 */
    PuImport findByPendingKey(@Param("studentId") Long studentId,
                              @Param("academicYear") String academicYear);

    /** 该生该学年当前生效记录（3），没有返回 null。 */
    PuImport findByActiveKey(@Param("studentId") Long studentId,
                             @Param("academicYear") String academicYear);

    int countTodayByUser(@Param("userId") Long userId);

    /** 任务领取：只有仍为待识别的行会被抢到（CAS，防多线程重复识别）。 */
    int claimForRecognition(@Param("id") Long id);

    /** 识别成功：1 → 2（待审核），同时写入识别结果。 */
    int finishRecognition(PuImport item);

    /** 识别失败：1 → 5，保留已识别的字段便于排查。 */
    int failRecognition(PuImport item);

    /** 提交线程池被拒：0 → 5。 */
    int failPending(@Param("id") Long id, @Param("errorMessage") String errorMessage);

    /** 审核通过：2 → 3。 */
    int approve(@Param("id") Long id,
                @Param("reviewerId") Long reviewerId,
                @Param("remark") String remark);

    /** 审核驳回：2 → 4。 */
    int reject(@Param("id") Long id,
               @Param("reviewerId") Long reviewerId,
               @Param("remark") String remark);

    /** 新的记录生效前，把该生该学年旧的生效记录置为 6（释放 active 唯一位）。 */
    int replaceActive(@Param("studentId") Long studentId,
                      @Param("academicYear") String academicYear);

    /** 启动恢复：把卡在"识别中"的任务退回待识别（进程重启导致的中断）。 */
    int releaseStuckTasks();

    /** 按状态取一批 ID（启动恢复/补偿用）。 */
    List<Long> findIdsByStatus(@Param("status") Integer status, @Param("limit") Integer limit);

    /** 当前映射版本下各类别对应的维度（只读 assess_pu_category_mapping）。 */
    List<PuCategoryMappingRow> findMappings(@Param("mappingVersion") String mappingVersion);
}