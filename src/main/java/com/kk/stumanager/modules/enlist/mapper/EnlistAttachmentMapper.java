package com.kk.stumanager.modules.enlist.mapper;

import com.kk.stumanager.modules.enlist.entity.EnlistAttachment;
import com.kk.stumanager.modules.enlist.vo.EnlistAttachmentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 征兵材料附件数据访问层。 */
@Mapper
public interface EnlistAttachmentMapper {

    int insert(EnlistAttachment attachment);

    List<EnlistAttachmentVO> findByEnlistId(Long enlistId);

    EnlistAttachment findByIdAndEnlistId(@Param("id") Long id, @Param("enlistId") Long enlistId);

    int deleteByIdAndEnlistId(@Param("id") Long id, @Param("enlistId") Long enlistId);

    int countByEnlistId(Long enlistId);
}
