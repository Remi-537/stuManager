package com.kk.stumanager.module.disc.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.disc.dto.DiscCaseCreate;
import com.kk.stumanager.module.disc.dto.DiscCaseQuery;
import com.kk.stumanager.module.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.module.disc.vo.DiscCaseVO;

/**
 * 违纪处分业务接口（第 13 课：登记 + 决定 + 状态机第一讲）。
 *
 * 数据权限铁律（与请假模块同源）：
 * 辅导员只能登记/处理本班学生，书记只能本院，学生只能查自己的事件——
 * 身份从登录态（StpUtil）推导，绝不信任前端传来的任何 id。
 */
public interface DiscService {

    /** 登记违纪事件（辅导员/书记/admin；学生必须在本人的数据范围内），返回事件 ID */
    Long createCase(DiscCaseCreate dto);

    /** 作出处分决定（事件 0待处理→1已处分 + 决定落库 0决定中，同事务），返回决定 ID */
    Long createDecision(Long caseId, DiscDecisionCreate dto);

    /** 告知生效（决定 0决定中→1已生效，状态机校验 + 消息通知） */
    void effect(Long decisionId);

    /** 事件分页（admin 全部 / 书记本院 / 辅导员本班 / 学生本人） */
    PageResult<DiscCaseVO> page(DiscCaseQuery query);
}
