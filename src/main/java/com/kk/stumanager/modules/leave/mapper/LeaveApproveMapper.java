package com.kk.stumanager.modules.leave.mapper;

import com.kk.stumanager.modules.leave.entity.LeaveApprove;
import com.kk.stumanager.modules.leave.vo.LeaveApproveVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 请假审批记录数据访问层（手写 SQL）。SQL 在 resources/mapper/leave/LeaveApproveMapper.xml。
 *
 * 只 insert + 查——不提供 update/delete（审批留痕不可篡改，第 11 课设计兑现）。
 */
@Mapper
public interface LeaveApproveMapper {

    /** 落一条审批记录 */
    int insert(LeaveApprove approve);

    /** 某申请的审批历史（时间正序：先辅导员后书记） */
    List<LeaveApprove> findByApplyId(Long applyId);

    /** 第 44 课：某申请的审批历史 VO（JOIN sys_user 带出审批人姓名，时间正序——详情时间线用） */
    List<LeaveApproveVO> findVoListByApplyId(@Param("applyId") Long applyId);
}
