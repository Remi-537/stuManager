package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.entity.SysMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 站内消息数据访问层（手写 SQL）。SQL 在 resources/mapper/system/SysMessageMapper.xml。
 *
 * 当前模块设计约束：查询条件 read 可空（null=全部、0=未读、1=已读），
 * XML 里用 &lt;if&gt; 动态拼接——可空条件不拼 WHERE 子句，避免"false 条件"污染查询。
 */
@Mapper
public interface SysMessageMapper {

    /** 新增消息 */
    int insert(SysMessage message);

    /** 按主键查询 */
    SysMessage findById(Long id);

    /** 某接收人的消息分页（read 可空：null=全部 / 0=未读 / 1=已读；最新在前） */
    List<SysMessage> findPageByUserId(@Param("userId") Long userId,
                                      @Param("read") Integer read,
                                      @Param("offset") long offset,
                                      @Param("pageSize") int pageSize);

    /** 同条件统计总数 */
    long countByUserId(@Param("userId") Long userId, @Param("read") Integer read);

    /** 某接收人的未读数 */
    long countUnreadByUserId(@Param("userId") Long userId);

    /** 标为已读（按主键） */
    int markReadById(Long id);

    /** 全部标为已读（按接收人） */
    int markAllReadByUserId(@Param("userId") Long userId);
}
