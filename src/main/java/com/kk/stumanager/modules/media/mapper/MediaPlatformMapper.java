package com.kk.stumanager.modules.media.mapper;

import com.kk.stumanager.modules.media.dto.MediaPlatformQuery;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 媒体平台字典数据访问层（第 48 课）。手写 SQL，XML 在 resources/mapper/media/MediaPlatformMapper.xml。
 */
@Mapper
public interface MediaPlatformMapper {

    /** 启用且未删除的平台，按 sort_order 升序（登记下拉/前端标签页数据源） */
    List<MediaPlatform> findAllActive();

    MediaPlatform findById(Long id);

    /** 名称查重（含已停用；deleted=0 范围内唯一） */
    long countByName(String name);

    List<MediaPlatform> findByQuery(MediaPlatformQuery query);

    long findCountByQuery(MediaPlatformQuery query);

    int insert(MediaPlatform platform);

    int update(MediaPlatform platform);

    int softDelete(Long id);

    /** 该平台上已登记的作品数（删除前引用校验：>0 不许删，只停不删） */
    long countArticlesByPlatformId(Long platformId);
}
