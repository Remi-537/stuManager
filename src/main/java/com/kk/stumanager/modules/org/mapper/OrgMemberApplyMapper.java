package com.kk.stumanager.modules.org.mapper;

import com.kk.stumanager.modules.org.dto.OrgMemberApplyQuery;
import com.kk.stumanager.modules.org.entity.OrgMemberApply;
import com.kk.stumanager.modules.org.vo.OrgMemberApplyVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 入社/任职申请 Mapper（org_member_apply）。
 *
 * XML：resources/mapper/org/OrgMemberApplyMapper.xml。
 * updateApprove/updateReject 带 status=0 前置条件（并发双击/双审批人只有一方生效）。
 */
@Mapper
public interface OrgMemberApplyMapper {

    /** 新增申请（useGeneratedKeys 回填 id） */
    int insert(OrgMemberApply apply);

    /** 按主键查实体（含已删除行，Service 自行判断） */
    OrgMemberApply findByIdAny(@Param("id") Long id);

    /** 某学生在某组织的待审批申请（重复提交校验；无则 null） */
    OrgMemberApply findPendingByUnitAndStudent(@Param("unitId") Long unitId, @Param("studentId") Long studentId);

    /** 申请分页（我的申请 / 组织待审 / 院级待审共用） */
    List<OrgMemberApplyVO> findByQuery(OrgMemberApplyQuery query);

    /** 申请分页计数（与 findByQuery 共用 where 片段） */
    long findCountByQuery(OrgMemberApplyQuery query);

    /** 审批通过（仅 status=0 的行生效，返回 0 表示已被处理） */
    int updateApprove(@Param("id") Long id, @Param("reviewerId") Long reviewerId, @Param("opinion") String opinion);

    /** 审批驳回（意见必填，仅 status=0 的行生效） */
    int updateReject(@Param("id") Long id, @Param("reviewerId") Long reviewerId, @Param("opinion") String opinion);
}
