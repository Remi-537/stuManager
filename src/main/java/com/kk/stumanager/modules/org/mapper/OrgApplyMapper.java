package com.kk.stumanager.modules.org.mapper;

import com.kk.stumanager.modules.org.dto.OrgApplyQuery;
import com.kk.stumanager.modules.org.entity.OrgApply;
import com.kk.stumanager.modules.org.vo.OrgApplyVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 组织申请 Mapper（org_apply）。
 *
 * XML：resources/mapper/org/OrgApplyMapper.xml。
 * updateApprove/updateReject 分开写（UPDATE 带状态前置条件 status=0，防并发重复审批）。
 */
@Mapper
public interface OrgApplyMapper {

    /** 新增申请（useGeneratedKeys 回填 id） */
    int insert(OrgApply apply);

    /** 按主键查实体（含已删除行，Service 自行判断） */
    OrgApply findByIdAny(@Param("id") Long id);

    /** 申请分页（我的申请 / 待我审批共用，联申请人、审批人、学院、目标组织） */
    List<OrgApplyVO> findByQuery(OrgApplyQuery query);

    /** 申请分页计数（与 findByQuery 共用 where 片段） */
    long findCountByQuery(OrgApplyQuery query);

    /** 审批通过（仅 status=0 的行生效，返回 0 表示已被处理） */
    int updateApprove(@Param("id") Long id, @Param("reviewerId") Long reviewerId, @Param("opinion") String opinion);

    /** 审批驳回（意见必填，仅 status=0 的行生效） */
    int updateReject(@Param("id") Long id, @Param("reviewerId") Long reviewerId, @Param("opinion") String opinion);
}
