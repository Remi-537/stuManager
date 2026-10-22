package com.kk.stumanager.modules.assess.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.assess.dto.AssessIndicatorCreate;
import com.kk.stumanager.modules.assess.dto.AssessImportResult;
import com.kk.stumanager.modules.assess.dto.AssessRecordCreate;
import com.kk.stumanager.modules.assess.dto.AssessResultQuery;
import com.kk.stumanager.modules.assess.dto.AssessSchemeCreate;
import com.kk.stumanager.modules.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.modules.assess.entity.AssessRecord;
import com.kk.stumanager.modules.assess.entity.AssessResult;
import com.kk.stumanager.modules.assess.vo.AssessIndicatorVO;
import com.kk.stumanager.modules.assess.vo.AssessResultVO;
import com.kk.stumanager.modules.assess.vo.AssessSchemeVO;

import java.util.List;
import com.kk.stumanager.modules.assess.entity.AssessScheme;
import com.kk.stumanager.modules.assess.entity.AssessIndicator;

/**
 * 综合素质测评业务接口（第 23 课；第 43 课"方案院级化"）。
 * 接口 = 模块的"能力契约"：方法名只说做什么，不说怎么做——Controller 只认这里。
 *
 * 角色分工（第 21 课口径，第 29/36/43 课收敛）：
 *   dean：本院方案全生命周期（建/配权重/启用/计算/锁定）+ 指标维护，数据范围本院；
 *   secretary：本院结果发布/公示；
 *   counselor：本院方案内给本班学生打分（班评/辅导员评）；
 *   student：本院启用方案自评 + 查本人已发布结果；
 *   admin：系统兜底全量（建方案须显式指定归属学院）。
 *
 * 第 43 课口径：指标树=全校共享标准库（不分院）；方案=本院资产（college_id 收窄可见/可写范围）；
 * 打分与结果不加列，跟方案走，写路径补"学生学院==方案学院"一致性校验。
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

    /** 方案分页（第 43 课：按归属学院收敛——admin 全量，其他角色本院；学院拿不到恒不匹配） */
    PageResult<AssessSchemeVO> schemePage(AssessSchemeQuery query);

    /** 建方案（初始=草稿）+ 批量落权重；归属学院按角色口径（admin 必传、教师强制本院） */
    Long schemeCreate(AssessSchemeCreate dto);

    /** 编辑方案（仅草稿且本院；清旧权重重建；归属学院不可改） */
    void schemeUpdate(Long id, AssessSchemeCreate dto);

    /** 方案权重明细（编辑回显用；第 43 课：先过本院闸，跨院 404 防探测） */
    List<AssessSchemeVO.IndicatorWeightVO> schemeIndicators(Long schemeId);

    /** 启用（本院草稿→启用；校验权重和=100 + 日期合法；启用后开放打分） */
    void schemeEnable(Long id);

    /** 计算总分与排名（本院启用态 + 已截止；清旧全量重算，事务包裹） */
    void schemeCalculate(Long id);

    /** 锁定（本院启用→锁定；须已计算；锁定后禁止打分/重算） */
    void schemeLock(Long id);

    // ===== 打分 =====

    /** 打分提交（upsert：同一 学生×指标×评分人类型 重评=改分；窗口期/范围/学生学院==方案学院（第 43 课）/角色-类型匹配校验） */
    void scoreSubmit(AssessRecordCreate dto);

    /** 打分面板回显（某方案+某学生已有评分；student 只能查本人、教师按范围） */
    List<AssessRecord> recordPanel(Long schemeId, Long studentId);

    /** 打分模板导入（第 29 课整改 22）：按学号+指标编码逐行 upsert，坏行只记错误不影响好行（第 43 课：越院行记"该生不在本方案的学院范围内"） */
    AssessImportResult importRecords(Long schemeId, java.io.InputStream inputStream);

    // ===== 结果 =====

    /** 结果分页（数据范围：dean/书记本院、辅导员本班、学生本人且仅已发布） */
    PageResult<AssessResultVO> resultPage(AssessResultQuery query);

    /** 发布（结果 0→1，方案级批量，限本院方案；学生对本人可见自此开始） */
    void resultPublish(Long schemeId);

    /** 公示（结果 1→2，方案级批量，限本院方案；终态） */
    void resultPublicize(Long schemeId);

    /**
     * 某方案下某学生的测评结果（跨模块资格校验入口：award 评奖时查综测排名）。
     *
     * 【为什么开这个口子】评奖要校验"综测排名进前 N"，属于典型的跨模块业务规则；
     * award 模块只依赖本接口，不碰 assess 的表/Mapper——**跨模块只走接口，不走表**，
     * 这样 assess 内部换实现（比如排名改 SQL 窗口函数）时 award 完全无感。
     *
     * @return 结果行；null = 该生在该方案下无结果（未参与/未计算）
     * @apiNote 调用方需自行判断结果是否已发布（status &lt; 1 表示还在草稿，不能作为评奖依据）
     */
    AssessResult findResult(Long schemeId, Long studentId);

    /**
     * 某方案的全部测评结果（跨模块批量取数入口：award 定名单时一次取全）。
     *
     * 【为什么要批量版】定名单要对候选池排序，若逐个候选调 findResult 就是 N+1；
     * 先一次查全方案结果、在内存建 Map&lt;studentId, 结果&gt; 再排序，是跨模块协作的正确姿势。
     *
     * @return 结果行列表（可能为空）
     */
    List<AssessResult> findResults(Long schemeId);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的测评方案记录 */
    PageResult<AssessScheme> recycleAssessSchemePage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreAssessScheme(Long id);
    void hardDeleteRecycledScheme(Long id);


    /** 回收站分页（管理员）：查询已软删（deleted=1）的测评指标记录 */
    PageResult<AssessIndicator> recycleAssessIndicatorPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreAssessIndicator(Long id);

}
