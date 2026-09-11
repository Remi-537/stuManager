package com.kk.stumanager.modules.media.mapper;

import com.kk.stumanager.modules.media.dto.MediaInfoQuery;
import com.kk.stumanager.modules.media.entity.MediaInfo;
import com.kk.stumanager.modules.media.vo.MediaInfoVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 媒体信息数据访问层（手写 SQL）。SQL 在 resources/mapper/media/MediaInfoMapper.xml。
 */
@Mapper
public interface MediaInfoMapper {

    /** 登记落库（自增主键回填） */
    int insert(MediaInfo info);

    /** 按主键查询（未删除） */
    MediaInfo findById(Long id);

    /** 管理列表（数据范围条件由 Service 填充） */
    List<MediaInfoVO> findByQuery(MediaInfoQuery query);

    /** 管理列表计数 */
    long findCountByQuery(MediaInfoQuery query);

    /** 编辑（动态字段更新） */
    int update(MediaInfo info);

    /** 软删除（deleted=1） */
    int softDelete(@Param("id") Long id);
}