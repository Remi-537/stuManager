package com.kk.stumanager.modules.notice.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.notice.dto.NoticeCreate;
import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.vo.NoticeVO;
import com.kk.stumanager.modules.notice.entity.Notice;

/**
 * 公告通知业务层（第 44 课⑥）。
 */
public interface NoticeService {

    /** 公告分页：可见范围=本院+全校（admin 全量；学生看不到草稿） */
    PageResult<NoticeVO> page(NoticeQuery query);

    /** 公告详情（同可见性口径，越权/不可见 404） */
    NoticeVO detail(Long id);

    /** 新建公告：教师落本院、admin 落全校（college_id=NULL）；publishNow=true 直接发布 */
    Long create(NoticeCreate dto);

    /** 编辑公告：仅草稿可改，且只能改自己学院范围内发布的公告 */
    void update(Long id, NoticeCreate dto);

    /** 发布公告：草稿 → 已发布（CAS） */
    void publish(Long id);

    /** 撤回公告：已发布 → 草稿（CAS） */
    void revoke(Long id);

    /** 删除公告：仅草稿/已撤回可删（CAS 前置：先撤回再删） */
    void delete(Long id);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的公告通知记录 */
    PageResult<Notice> recycleNoticePage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreNotice(Long id);

    /** 从回收站彻底删除（管理员）：仅 deleted=1 可删；记录不存在或未被删除抛 404 */
    void hardDeleteNotice(Long id);

}