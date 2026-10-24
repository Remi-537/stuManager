package com.kk.stumanager.modules.notice.mapper;

import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.entity.Notice;
import com.kk.stumanager.modules.notice.entity.NoticeAttachment;
import com.kk.stumanager.modules.notice.vo.NoticeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公告通知数据访问层（手写 SQL，第 44 课⑥）。XML 在 resources/mapper/notice/NoticeMapper.xml。
 */
@Mapper
public interface NoticeMapper {

    int insert(Notice notice);

    NoticeVO findByIdVO(Long id);

    Notice findById(Long id);

    List<NoticeVO> findByQuery(NoticeQuery query);

    long findCountByQuery(NoticeQuery query);

    /** 编辑（仅草稿可改由 Service 状态阀保证） */
    int update(Notice notice);

    /**
     * 状态 CAS 流转（第 36 课口径）：带期望的当前状态。
     *
     * @return 影响行数；0 = 已被并发处理
     */
    int updateStatus(@Param("id") Long id,
                     @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus,
                     @Param("publishTime") LocalDateTime publishTime);

    /** 删除草稿（CAS：status=0 前置；影响行数 0 = 已发布/已被并发处理） */
    int softDeleteDraft(@Param("id") Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<Notice> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

    /** 回收站彻底删除（CAS：仅 deleted=1 可删）；返回影响行数 */
    int hardDeleteById(@Param("id") Long id);

    /** 批量写入公告附件（调用方保证 items 非空） */
    int batchInsertAttachments(@Param("noticeId") Long noticeId,
                               @Param("items") List<NoticeAttachment> items);

    /** 清空某公告的全部附件（编辑替换 / 彻底删除时使用） */
    int deleteAttachmentsByNoticeId(@Param("noticeId") Long noticeId);

    /** 查某公告的附件（按上传顺序） */
    List<NoticeAttachment> findAttachmentsByNoticeId(@Param("noticeId") Long noticeId);

}