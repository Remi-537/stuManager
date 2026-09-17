package com.kk.stumanager.modules.media.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaPlatformCreate;
import com.kk.stumanager.modules.media.dto.MediaPlatformQuery;
import com.kk.stumanager.modules.media.dto.MediaPlatformUpdate;
import com.kk.stumanager.modules.media.entity.MediaPlatform;

import java.util.List;

/**
 * 媒体平台字典业务层（第 48 课）。
 */
public interface MediaPlatformService {

    /** 启用平台列表（登记下拉/前端标签页数据源，仅需登录） */
    List<MediaPlatform> listEnabled();

    /** 平台分页（字典管理页，media:platform:list） */
    PageResult<MediaPlatform> page(MediaPlatformQuery query);

    /** 新增平台（名称唯一） */
    Long create(MediaPlatformCreate dto);

    /** 编辑平台（改名/排序/启停；改名不影响历史作品快照） */
    void update(Long id, MediaPlatformUpdate dto);

    /** 删除平台（软删；有作品引用时禁删，引导用"停用"） */
    void delete(Long id);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的媒体平台字典记录 */
    PageResult<MediaPlatform> recycleMediaPlatformPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreMediaPlatform(Long id);

}