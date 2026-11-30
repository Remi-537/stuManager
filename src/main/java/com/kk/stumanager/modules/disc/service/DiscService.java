package com.kk.stumanager.modules.disc.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.disc.dto.DiscAppealCreate;
import com.kk.stumanager.modules.disc.dto.DiscAppealHandleCreate;
import com.kk.stumanager.modules.disc.dto.DiscAppealQuery;
import com.kk.stumanager.modules.disc.dto.DiscCaseCreate;
import com.kk.stumanager.modules.disc.dto.DiscCaseQuery;
import com.kk.stumanager.modules.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.modules.disc.dto.DiscRemoveApproveCreate;
import com.kk.stumanager.modules.disc.dto.DiscRemoveCreate;
import com.kk.stumanager.modules.disc.dto.DiscRemoveQuery;
import com.kk.stumanager.modules.disc.vo.DiscAppealVO;
import com.kk.stumanager.modules.disc.vo.DiscCaseDetailVO;
import com.kk.stumanager.modules.disc.vo.DiscCaseVO;
import com.kk.stumanager.modules.disc.vo.DiscRemoveVO;

/**
 * 违纪处分业务接口（登记 + 决定 + 状态机第一讲）。
 *
 * 数据权限铁律（与请假模块同源）：
 * 辅导员只能登记/处理本班学生，书记只能本院，学生只能查自己的事件——
 * 身份从登录态（StpUtil）推导，绝不信任前端传来的任何 id。
 */
public interface DiscService {

    /** 登记违纪事件（辅导员/书记/dean；学生必须在本人的数据范围内），返回事件 ID */
    Long createCase(DiscCaseCreate dto);

    /** 作出处分决定（事件 0待处理→1已处分 + 决定落库 0决定中，同事务），返回决定 ID */
    Long createDecision(Long caseId, DiscDecisionCreate dto);

    /** 告知生效（决定 0决定中→1已生效，状态机校验 + 消息通知） */
    void effect(Long decisionId);

    /** 事件分页（dean/书记本院 / 辅导员本班 / 学生本人） */
    PageResult<DiscCaseVO> page(DiscCaseQuery query);

    /** 导出当前筛选条件和数据权限范围内全部违纪事件。 */
    byte[] exportCases(DiscCaseQuery query);

    /**
     * 事件详情聚合：事件 + 最新处分决定 + 全部申诉记录 + 全部解除申请记录。
     *
     * 数据范围同事件分页（dean/书记本院 / 辅导员本班 / 学生本人）；
     * 越权与不存在同口径返回 404（防探测——别人的事件"不存在"）。
     */
    DiscCaseDetailVO caseDetail(Long caseId);

    Long appeal(DiscAppealCreate dto);

    Long removeApply(DiscRemoveCreate dto);

    String approveRemove(Long removeId, DiscRemoveApproveCreate dto);

    /** 处理申诉（维持原决定 / 撤销处分，撤销时联动决定状态机），返回处理结果文案 */
    String handleAppeal(Long appealId, DiscAppealHandleCreate dto);

    /** 申诉分页（dean/书记本院 / 学生本人） */
    PageResult<DiscAppealVO> appealPage(DiscAppealQuery query);

    /** 解除申请分页（dean/书记本院 / 学生本人） */
    PageResult<DiscRemoveVO> removePage(DiscRemoveQuery query);

    /**
     * 学生是否存在"未解除"的处分（跨模块资格校验入口：award 评奖前置校验）。
     *
     * 【口径】status 0决定中 / 1已生效 都算"处分在身"；2已解除不算。
     * 为什么"决定中"也算：评奖是正向激励，宁可等处分落定后再评，也不让可能被处分的人先拿奖。
     *
     * @return true = 有未解除处分（不可评奖）
     */
    boolean hasActiveDiscipline(Long studentId);
}
