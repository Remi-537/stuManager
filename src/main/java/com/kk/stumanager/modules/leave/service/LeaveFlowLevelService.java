package com.kk.stumanager.modules.leave.service;

import com.kk.stumanager.modules.leave.dto.LeaveFlowLevelSave;
import com.kk.stumanager.modules.leave.entity.LeaveFlowLevel;
import com.kk.stumanager.modules.leave.vo.LeaveFlowLevelVO;

import java.util.Collection;
import java.util.List;

/**
 * 请假审批层级配置服务（第 57 课：层级数不限，每级可配角色 + 天数上限）。
 *
 * 被三处使用：
 *   ① 配置页（管理员维护）—— listLevels / replaceLevels；
 *   ② 审批流（LeaveApplyServiceImpl）—— 当前级别是谁、同意后是否升级、级别文案；
 *   ③ 仪表盘待办口径（DashboardServiceImpl）—— "哪些级别归辅导员/院领导处理"。
 */
public interface LeaveFlowLevelService {

    /** 全部层级（按级别升序，含文案），供配置页与前端页签使用 */
    List<LeaveFlowLevelVO> listLevels();

    /** 某级别实体（不存在返回 null） */
    LeaveFlowLevel findLevel(int levelNo);

    /** 最大级别序号（无配置时返回 0） */
    int maxLevelNo();

    /** 覆盖式保存：按传入顺序重排级别序号 1..N（同事务全量替换） */
    void replaceLevels(List<LeaveFlowLevelSave> levels);

    /** 某级别的角色编码列表（配置缺失时返回空列表） */
    List<String> roleCodesOf(int levelNo);

    /** 级别文案（如 第1级 · 辅导员；配置缺失时回落 "第N级"） */
    String levelText(int levelNo);

    /**
     * 这些角色"负责"哪些级别 —— 用于按角色统计待办（仪表盘）。
     *
     * 例：配置为 1 级=辅导员、2 级=学工书记 时，
     *     levelNosForRoles(["counselor"]) → [1]；levelNosForRoles(["secretary","dean"]) → [2]。
     * 返回空列表表示"没有级别由这些角色负责"（计数应得 0，不能当成"全部"）。
     */
    List<Integer> levelNosForRoles(Collection<String> roleCodes);
}
