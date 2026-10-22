package com.kk.stumanager.modules.assess.mapper;

import com.kk.stumanager.modules.assess.dto.AssessResultQuery;
import com.kk.stumanager.modules.assess.entity.AssessResult;
import com.kk.stumanager.modules.assess.vo.AssessResultVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 测评结果数据访问层（手写 SQL）。SQL 在 resources/mapper/assess/AssessResultMapper.xml。
 * 计算的写入三部曲：deleteBySchemeId 清旧 → Service 内存算总分+排名 → insertBatch 落库；
 * updateStatusByScheme 是发布/公示的方案级批量推进（一行 UPDATE 搞定，无需逐行）。
 */
@Mapper
public interface AssessResultMapper {

    /** 批量插入（计算结果落库；foreach 一条 INSERT） */
    int insertBatch(@Param("list") List<AssessResult> list);

    /**
     * 按方案清"草稿"结果（重算前清旧——计算是幂等的"全量重算"）。
     * H-14：只删 status=draftStatus 的行，返回影响行数；调用方核对行数，
     * 少了说明有行已被发布/公示（TOCTOU），必须拒绝重算而不是静默抹掉。
     */
    int deleteBySchemeId(@Param("schemeId") Long schemeId, @Param("draftStatus") Integer draftStatus);
    int hardDeleteAllBySchemeId(@Param("schemeId") Long schemeId);

    /** 分页查询：JOIN 学生/班级带出姓名班级（数据范围条件 Service 拼好再传） */
    List<AssessResultVO> findByQuery(AssessResultQuery query);

    long findCountByQuery(AssessResultQuery query);

    /** 某方案+某学生的结果（学生查本人） */
    AssessResult findBySchemeAndStudent(@Param("schemeId") Long schemeId,
                                        @Param("studentId") Long studentId);

    /** 某方案全部结果（跨模块批量校验用：award 定名单时一次取全，避免循环查库 N+1） */
    List<AssessResult> findByScheme(@Param("schemeId") Long schemeId);

    /** 方案级批量推进结果状态（发布 0→1 / 公示 1→2；一条 UPDATE 全方案生效） */
    int updateStatusByScheme(@Param("schemeId") Long schemeId,
                             @Param("fromStatus") Integer fromStatus,
                             @Param("toStatus") Integer toStatus);

    /** 方案下结果行数（锁定前校验"已计算"：0 行=没算过不许锁） */
    long countBySchemeId(@Param("schemeId") Long schemeId);
}
