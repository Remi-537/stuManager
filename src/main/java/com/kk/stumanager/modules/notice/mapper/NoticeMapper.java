package com.kk.stumanager.modules.notice.mapper;

import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.entity.Notice;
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

    int softDelete(@Param("id") Long id);
}
