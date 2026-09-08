package com.kk.stumanager.module.assess.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.assess.dto.AssessIndicatorCreate;
import com.kk.stumanager.module.assess.dto.AssessRecordCreate;
import com.kk.stumanager.module.assess.dto.AssessResultQuery;
import com.kk.stumanager.module.assess.dto.AssessSchemeCreate;
import com.kk.stumanager.module.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.module.assess.entity.AssessRecord;
import com.kk.stumanager.module.assess.vo.AssessIndicatorVO;
import com.kk.stumanager.module.assess.vo.AssessResultVO;
import com.kk.stumanager.module.assess.vo.AssessSchemeVO;

import java.util.List;

/**
 * 综合素质测评业务接口（第 23 课）。
 * 接口 = 模块的"能力契约"：方法名只说做什么，不说怎么做——Controller 只认这里。
 *
 * 角色分工（第 21 课口径）：
 *   dean：方案全生命周期（建/配权重/启用/计算/锁定）+ 指标维护，数据范围本院；
 *   secretary：结果发布/公示（本院）；
 *   counselor/student_admin：打分（班评/辅导员评，本班）；
 *   student：自评 + 查本人已发布结果。
 */
public interface AssessService {

    // ===== 指标库 =====

    /** 指标树（两级：维度→叶子；组树在内存完成） */
    List<AssessIndicatorVO> indicatorTree();

    /** 新建/编辑指标（id null=新建；level 由 parentId 推导） */
    Long indicatorSave(AssessIndicatorCreate dto);

    /** 删除指标（被方案引用禁止删除——引用保护） */
    void indicatorDelete(Long id);

    // ===== 测评方案 =====

    /** 方案分页（全院统一，无数据范围） */
    PageResult<AssessSchemeVO> schemePage(AssessSchemeQuery query);

    /** 建方案（初始=草稿）+ 批量落权重 */
    Long schemeCreate(AssessSchemeCreate dto);

    /** 编辑方案（仅草稿：清旧权重重建） */
    void schemeUpdate(Long id, AssessSchemeCreate dto);

    /** 方案权重明细（编辑回显用） */
    List<AssessSchemeVO.IndicatorWeightVO> schemeIndicators(Long schemeId);

    /** 启用（草稿→启用；校验权重和=100 + 日期合法；启用后开放打分） */
    void schemeEnable(Long id);

    /** 计算总分与排名（启用态 + 已截止；清旧全量重算，事务包裹） */
    void schemeCalculate(Long id);

    /** 锁定（启用→锁定；须已计算；锁定后禁止打分/重算） */
    void schemeLock(Long id);

    // ===== 打分 =====

    /** 打分提交（upsert：同一 学生×指标×评分人类型 重评=改分；窗口期/范围/角色-类型匹配校验） */
    void scoreSubmit(AssessRecordCreate dto);

    /** 打分面板回显（某方案+某学生已有评分；student 只能查本人、教师按范围） */
    List<AssessRecord> recordPanel(Long schemeId, Long studentId);

    // ===== 结果 =====

    /** 结果分页（数据范围：dean/书记本院、辅导员本班、学生本人且仅已发布） */
    PageResult<AssessResultVO> resultPage(AssessResultQuery query);

    /** 发布（结果 0→1，方案级批量；学生对本人可见自此开始） */
    void resultPublish(Long schemeId);

    /** 公示（结果 1→2，方案级批量；终态） */
    void resultPublicize(Long schemeId);
}
