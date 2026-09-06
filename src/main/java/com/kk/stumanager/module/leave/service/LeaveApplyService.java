package com.kk.stumanager.module.leave.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.leave.dto.LeaveApproveCreate;
import com.kk.stumanager.module.leave.dto.LeaveApplyCreate;
import com.kk.stumanager.module.leave.dto.LeaveApplyQuery;
import com.kk.stumanager.module.leave.dto.LeaveReturnCreate;
import com.kk.stumanager.module.leave.vo.LeaveApplyVO;

/**
 * 请假申请业务接口（第 11 课：状态机第一步——提交申请 + 我的申请）。
 *
 * 数据权限铁律：学生只能操作/查看【自己】的申请——
 * 申请人身份从登录态（StpUtil）推导，绝不信任前端传来的任何 id。
 */
public interface LeaveApplyService {

    /** 提交请假申请：校验时间/类型，计算天数（0.5 步进），初始状态=待辅导员审批，返回申请 ID */
    Long apply(LeaveApplyCreate dto);

    /** 我的申请分页（登录学生本人，最新在前） */
    PageResult<LeaveApplyVO> myPage(int pageNum, int pageSize);

    // ===== 第 12 课：多级审批 + 销假 =====

    /**
     * 审批（辅导员一级 / 书记二级）：
     * 状态机三重校验（状态可转移 + 级别匹配 + 数据范围），落审批记录，发站内消息。
     */
    void approve(Long applyId, LeaveApproveCreate dto);

    /** 销假（已批准 → 已销假，回填销假时间与备注） */
    void returnBack(Long applyId, LeaveReturnCreate dto);

    /** 审批列表分页（按当前登录角色自动附加数据范围：admin 全部 / 书记本院 / 辅导员本班） */
    PageResult<LeaveApplyVO> approvePage(LeaveApplyQuery query);
}
