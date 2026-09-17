package com.kk.stumanager.modules.media.mapper;

import com.kk.stumanager.modules.media.dto.MediaArticleQuery;
import com.kk.stumanager.modules.media.entity.MediaArticle;
import com.kk.stumanager.modules.media.vo.MediaArticleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 宣传作品数据访问层（第 48 课）。手写 SQL，XML 在 resources/mapper/media/MediaArticleMapper.xml。
 */
@Mapper
public interface MediaArticleMapper {

    int insert(MediaArticle article);

    MediaArticle findById(Long id);

    MediaArticleVO findByIdVO(Long id);

    List<MediaArticleVO> findByQuery(MediaArticleQuery query);

    long findCountByQuery(MediaArticleQuery query);

    int update(MediaArticle article);

    int softDelete(Long id);

    /** 按平台统计：作品数/阅读合计/分值合计（filterCollegeId=null 全量，非空限本院） */
    List<Map<String, Object>> statisticsByPlatform(@Param("filterCollegeId") Long filterCollegeId);

    /** 按级别统计（level 为空归入"未标注"） */
    List<Map<String, Object>> statisticsByLevel(@Param("filterCollegeId") Long filterCollegeId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<MediaArticle> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}