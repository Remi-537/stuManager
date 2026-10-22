package com.kk.stumanager.modules.media.mapper;

import com.kk.stumanager.modules.media.dto.MediaPlatformQuery;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 媒体平台字典数据访问层（第 48 课）。手写 SQL，XML 在 resources/mapper/media/MediaPlatformMapper.xml。
 */
@Mapper
public interface MediaPlatformMapper {

    /** 启用且未删除的平台，按 sort_order 升序（登记下拉/前端标签页数据源） */
    List<MediaPlatform> findAllActive();

    MediaPlatform findById(Long id);
    MediaPlatform findByIdAny(Long id);

    /** 名称查重（含已停用；deleted=0 范围内唯一） */
    long countByName(String name);
    MediaPlatform findActiveByName(String name);
    MediaPlatform findActiveByNameForShare(String name);

    List<MediaPlatform> findByQuery(MediaPlatformQuery query);

    long findCountByQuery(MediaPlatformQuery query);

    int insert(MediaPlatform platform);

    int update(MediaPlatform platform);

    int softDelete(Long id);

    /** 该平台上已登记的作品数（删除前引用校验：>0 不许删，只停不删） */
    long countArticlesByPlatformId(Long platformId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<MediaPlatform> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
