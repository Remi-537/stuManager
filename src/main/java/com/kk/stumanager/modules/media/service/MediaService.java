package com.kk.stumanager.modules.media.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaInfoCreate;
import com.kk.stumanager.modules.media.dto.MediaInfoQuery;
import com.kk.stumanager.modules.media.dto.MediaInfoUpdate;
import com.kk.stumanager.modules.media.vo.MediaInfoVO;

/**
 * 媒体信息业务接口（第 39 课：教师登记型模块）。
 *
 * 数据范围规则：辅导员本班、书记/院长本院、admin 全量；
 * 学生仅可查看本人记录（myPage），不可登记/编辑/删除。
 */
public interface MediaService {

    /** 管理列表分页（辅导员本班、书记/院长本院） */
    PageResult<MediaInfoVO> page(MediaInfoQuery query);

    /** 我的媒体信息分页（学生本人记录） */
    PageResult<MediaInfoVO> myPage(MediaInfoQuery query);

    /** 详情（教师本人范围内可查） */
    MediaInfoVO detail(Long id);

    /** 登记（教师；为学生登记媒体信息），返回记录 ID */
    Long create(MediaInfoCreate dto);

    /** 编辑（教师；关联学生不可改） */
    void update(Long id, MediaInfoUpdate dto);

    /** 软删除（书记/院长/admin） */
    void delete(Long id);
}