package com.kk.stumanager.modules.media.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaArticleCreate;
import com.kk.stumanager.modules.media.dto.MediaArticleQuery;
import com.kk.stumanager.modules.media.dto.MediaArticleUpdate;
import com.kk.stumanager.modules.media.vo.MediaArticleVO;

import java.util.Map;

/**
 * 宣传作品业务层（第 48 课）。
 */
public interface MediaArticleService {

    /** 作品分页：admin 全量；书记/院长/辅导员=本院 */
    PageResult<MediaArticleVO> page(MediaArticleQuery query);

    /** 作品详情（同可见性口径，越权/不存在统一 404 防探测） */
    MediaArticleVO detail(Long id);

    /** 登记作品：平台须启用，快照平台名，学院=登记人学院 */
    Long create(MediaArticleCreate dto);

    /** 编辑作品（本院范围；null 字段不修改） */
    void update(Long id, MediaArticleUpdate dto);

    /** 删除作品（本院范围，软删） */
    void delete(Long id);

    /** 统计：按平台 + 按级别（数据范围同分页口径） */
    Map<String, Object> statistics();
}
