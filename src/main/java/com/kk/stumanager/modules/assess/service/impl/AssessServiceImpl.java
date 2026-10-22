package com.kk.stumanager.modules.assess.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.assess.dto.AssessIndicatorCreate;
import com.kk.stumanager.modules.assess.dto.AssessImportResult;
import com.kk.stumanager.modules.assess.dto.AssessRecordCreate;
import com.kk.stumanager.modules.assess.dto.AssessRecordImport;
import com.kk.stumanager.modules.assess.dto.AssessResultQuery;
import com.kk.stumanager.modules.assess.dto.AssessSchemeCreate;
import com.kk.stumanager.modules.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.modules.assess.entity.*;
import com.kk.stumanager.modules.assess.mapper.AssessIndicatorMapper;
import com.kk.stumanager.modules.assess.mapper.AssessRecordMapper;
import com.kk.stumanager.modules.assess.mapper.AssessResultMapper;
import com.kk.stumanager.modules.assess.mapper.AssessSchemeIndicatorMapper;
import com.kk.stumanager.modules.assess.mapper.AssessSchemeMapper;
import com.kk.stumanager.modules.assess.service.AssessService;
import com.kk.stumanager.modules.assess.vo.AssessImportStudent;
import com.kk.stumanager.modules.assess.vo.AssessIndicatorVO;
import com.kk.stumanager.modules.assess.vo.AssessResultVO;
import com.kk.stumanager.modules.assess.vo.AssessSchemeVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.kk.stumanager.modules.assess.entity.AssessScheme;
import com.kk.stumanager.modules.assess.entity.AssessIndicator;

/**
 * 综合素质测评业务实现（第 23 课 · 照抄学习版）。
 *
 * ★★★ 本文件用法（教学模式 v3，比 v2 更细——"步骤注释展开知识点"）★★★
 * - 每个业务方法体内：【不写实现】，只有三样东西——
 *   ① 分段注释 `// ── ① 标题 ──`：这一步干什么、为什么放这里（校验顺序有讲究）；
 *   ② 行级参考代码：每行以「// 」开头，你选中注释块按 Ctrl+/ 反转注释，照敲成真代码；
 *   ③ 步骤之间空行分隔——每敲完一段就编译一次（最小可编译步长，别一口气敲完）。
 * - 私有助手（requireRole/assertStudentInScope/applyScope/排名）已写好不用动：
 *   它们是"权限管道"，aid/disc/leave/party 五个模块长得一模一样——你已经抄过两轮，
 *   第三轮起就该当"库存零件"直接复用。这就是 DRY：重复三次的东西要沉淀。
 *
 * 【第 43 课"方案院级化"】方案不再是全院统一的公共规则——assess_scheme 加了 college_id：
 *   教师（dean=secretary）建/查/推进都收敛到本院，admin=系统兜底全量；
 *   指标树（assess_indicator）仍是全校共享的"指标标准库"（数据标准，无评审权限语义，不分院）；
 *   打分记录/结果不加列——它们跟着方案走，方案收窄后自然收窄；
 *   只在打分提交/导入补一条"学生学院==方案学院"一致性校验（不同院 400）。
 *   跨院访问方案的单查/写动作按**防探测 404**处理（不用 403 暴露"该方案存在"）。
 *
 * 【本课核心算法：calculate 的四步】（先背下来再动手）
 *   ① 取数：权重 + 打分各查【一次】（N+1 问题的反面教材——循环里查库=灾难）；
 *   ② 算分：按学生分组 → 每个叶子指标取三类评分的【算术平均】→ Σ(平均 × 权重/100)；
 *   ③ 排名：班/院两轮"分组降序 + 同分并列"——单遍扫描，与前一名同分则沿用名次；
 *   ④ 落库：先清旧（幂等）再批量插（一条 INSERT 多 VALUES，比逐行插快一个数量级）。
 *
 * 【BigDecimal 三铁律】（本课最容易翻车的地方，先记后写）
 *   铁律一：比较用 compareTo 不用 equals——new BigDecimal("85.00").equals(new
 *          BigDecimal("85.0")) 是 false！scale（小数位数）不同就不等；compareTo 只比值。
 *   铁律二：除法必须给 scale 和舍入模式，否则除不尽直接抛 ArithmeticException——
 *          divide(除数, 2, RoundingMode.HALF_UP)：保留 2 位、四舍五入。
 *   铁律三：乘除的中间结果多留 2 位精度（本课用 4 位），最后统一 setScale(2) 收敛——
 *          中途就舍成 2 位，多次累加后误差会被放大。
 */
@Slf4j
@Service
public class AssessServiceImpl implements AssessService {

    /**
     * 第 43 课：空范围哨兵值（学院 ID 永远为正，-1 恒不匹配）。
     * 【踩坑 #22】拿不到学院时绝不能"不拼条件"（不拼=全范围），必须显式落成不可能匹配的值。
     */
    private static final long EMPTY_SCOPE = -1L;

    // ===== 依赖注入（骨架，不用写）=====
    private final AssessIndicatorMapper assessIndicatorMapper;
    private final AssessSchemeMapper assessSchemeMapper;
    private final AssessSchemeIndicatorMapper assessSchemeIndicatorMapper;
    private final AssessRecordMapper assessRecordMapper;
    private final AssessResultMapper assessResultMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;

    public AssessServiceImpl(AssessIndicatorMapper assessIndicatorMapper,
                             AssessSchemeMapper assessSchemeMapper,
                             AssessSchemeIndicatorMapper assessSchemeIndicatorMapper,
                             AssessRecordMapper assessRecordMapper,
                             AssessResultMapper assessResultMapper,
                             StuStudentService stuStudentService,
                             EduClassService eduClassService,
                             SysUserService sysUserService) {
        this.assessIndicatorMapper = assessIndicatorMapper;
        this.assessSchemeMapper = assessSchemeMapper;
        this.assessSchemeIndicatorMapper = assessSchemeIndicatorMapper;
        this.assessRecordMapper = assessRecordMapper;
        this.assessResultMapper = assessResultMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
    }

    // ============================================================
    // 方法 1：indicatorTree —— 指标树（热身，找手感）
    // ============================================================
    // 【知识点：内存组树】
    // 树形数据两种取法：① 递归 SQL（子查询/CTE，数据库侧组好）；② 一次全查 + 内存分组。
    // 指标库只有十几行——② 性能无差且代码可测（不用 mock 数据库递归），教学项目选②。
    // 生产上指标库也不会大（一年加不了几个），②依然是好选择；部门树/菜单树同理。
    @Override
    public List<AssessIndicatorVO> indicatorTree() {

        // ── ① 一次全查（指标库体量小）──────────────────────────
        // List<AssessIndicator> all = assessIndicatorMapper.findAll();
        List<AssessIndicator> all = assessIndicatorMapper.findAll();

        // ── ② 实体转 VO + 按 parentId 分组 ─────────────────────
        // 【知识点：groupingBy 是"分组器不是排序器"】
        // Collectors.groupingBy(AssessIndicatorVO::getParentId) 返回 Map<父ID, 子列表>——
        // Map 的 key 是父指标 id，value 是挂它下面的所有孩子。findAll 已按 sort 排序，
        // 分组进 List 后【组内顺序保留】（toList 保持相遇顺序），所以不用二次排序。
        // Map<Long, List<AssessIndicatorVO>> byParent = all.stream()
        //         .map(i -> {
        //             AssessIndicatorVO vo = new AssessIndicatorVO();
        //             vo.setId(i.getId());
        //             vo.setParentId(i.getParentId());
        //             vo.setName(i.getName());
        //             vo.setCode(i.getCode());
        //             vo.setLevel(i.getLevel());
        //             vo.setMaxScore(i.getMaxScore());
        //             vo.setSort(i.getSort());
        //             vo.setStatus(i.getStatus());
        //             vo.setChildren(new ArrayList<>());   // 初始化空列表：叶子没有孩子但字段不能是 null（前端遍历炸）
        //             return vo;
        //         })
        //         .collect(Collectors.groupingBy(AssessIndicatorVO::getParentId));
        Map<Long, List<AssessIndicatorVO>> byParent = all.stream()
                .map(i -> {
                    AssessIndicatorVO vo = new AssessIndicatorVO();
                    vo.setId(i.getId());
                    vo.setParentId(i.getParentId());
                    vo.setName(i.getName());
                    vo.setCode(i.getCode());
                    vo.setLevel(i.getLevel());
                    vo.setMaxScore(i.getMaxScore());
                    vo.setSort(i.getSort());
                    vo.setStatus(i.getStatus());
                    vo.setChildren(new ArrayList<>());   // 初始化空列表：叶子没有孩子但字段不能是 null（前端遍历炸）
                    return vo;
                })
                .collect(Collectors.groupingBy(AssessIndicatorVO::getParentId));

        // ── ③ 根节点（parentId=0 的维度）+ 挂孩子 ───────────────
        // 【知识点：getOrDefault 防空】Map 里可能没有 key=0（全库被删光时），
        // getOrDefault(0L, List.of()) 返回不可变空列表而不是 null——下游 .stream() 不炸。
        // return byParent.getOrDefault(0L, List.of()).stream()
        //         .peek(dim -> dim.setChildren(byParent.getOrDefault(dim.getId(), List.of())))
        //         .collect(Collectors.toList());
        return byParent.getOrDefault(0L, List.of()).stream()
                 .peek(dim -> dim.setChildren(byParent.getOrDefault(dim.getId(), List.of())))
                 .collect(Collectors.toList());
    }

    // ============================================================
    // 方法 2：indicatorSave —— 指标新建/编辑
    // ============================================================
    // 【知识点：level 为什么不由前端传】
    // 若前端传 level，恶意/失误请求能造出"level=2 但 parentId=0"或"三级指标"——
    // 层级关系被破坏，组树时出现孤儿节点。**能从已有数据推导的字段，绝不信任输入**——
    // 这是"数据完整性靠约束"的思路：parentId 是唯一事实，level 是它的函数。
    @Override
    @Transactional
    public Long indicatorSave(AssessIndicatorCreate dto) {

        // ── ① 角色闸：指标维护仅 dean ────────────────────────────
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "指标维护由院长操作");
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "指标维护由院长操作");

        // ── ② level 由 parentId 推导 ─────────────────────────────
        // 默认 level=1（parentId=0 → 一级维度）；
        // parentId≠0 时：父必须存在（findById null → 404），且父必须是 level=1（
        // 挂在叶子上 = 造三级 → 400"最多两级"）——两级是本模块的树深上限，写死在业务规则里。
        // int level = 1;
        int level = 1;
        // if (dto.getParentId() != 0) {
        //     AssessIndicator parent = assessIndicatorMapper.findById(dto.getParentId());
        //     if (parent == null) {
        //         throw new BusinessException(ErrorCode.NOT_FOUND, "父指标不存在: id=" + dto.getParentId());
        //     }
        //     if (parent.getLevel() != 1) {
        //         throw new BusinessException(ErrorCode.BAD_REQUEST, "最多两级：只能挂在一级维度下");
        //     }
        //     level = 2;
        // }
        if (dto.getParentId() != 0){
            AssessIndicator parent =  assessIndicatorMapper.findById(dto.getParentId());
            if (parent == null){
                throw new BusinessException(ErrorCode.NOT_FOUND, "父指标不存在: id=" + dto.getParentId());
            }
            if (parent.getLevel() != 1){
                throw new BusinessException(ErrorCode.BAD_REQUEST, "最多两级：只能挂在一级维度下");
            }
            level = 2;
        }

        // ── ③ 新建 / 编辑 分流 ───────────────────────────────────
        // dto.getId()==null → 新建：new 实体、抄字段、insert、返回主键；
        // 否则编辑：findById 存在性 → 404；基于查出的实体改字段 → update。
        // 【知识点：为什么编辑要先查】① 存在性校验；② 只覆盖可编辑字段——
        // 查出来的实体带着 createTime 等 DB 字段，update 时原样写回，避免覆盖成 null。
        // if (dto.getId() == null) {
        //     AssessIndicator indicator = new AssessIndicator();
        //     indicator.setParentId(dto.getParentId());
        //     indicator.setName(dto.getName());
        //     indicator.setCode(dto.getCode());
        //     indicator.setLevel(level);
        //     indicator.setMaxScore(dto.getMaxScore());
        //     indicator.setSort(dto.getSort() == null ? 0 : dto.getSort());
        //     indicator.setCreateTime(LocalDateTime.now());
        //     assessIndicatorMapper.insert(indicator);
        //     return indicator.getId();
        // }
        if (dto.getId() == null){
                AssessIndicator indicator = new AssessIndicator();
                indicator.setParentId(dto.getParentId());
                indicator.setName(dto.getName());
                indicator.setCode(dto.getCode());
                indicator.setLevel(level);
                indicator.setMaxScore(dto.getMaxScore());
                indicator.setSort(dto.getSort() == null ? 0 : dto.getSort());
                indicator.setCreateTime(LocalDateTime.now());
                assessIndicatorMapper.insert(indicator);
                return indicator.getId();
        }
        // AssessIndicator exist = assessIndicatorMapper.findById(dto.getId());
        AssessIndicator exist =  assessIndicatorMapper.findById(dto.getId());
        // if (exist == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "指标不存在: id=" + dto.getId());
        // }
        if (exist == null){
            throw new BusinessException(ErrorCode.NOT_FOUND, "指标不存在: id=" + dto.getId());
        }
        // exist.setParentId(dto.getParentId());
        // exist.setName(dto.getName());
        // exist.setCode(dto.getCode());
        // exist.setLevel(level);
        // exist.setMaxScore(dto.getMaxScore());
        // exist.setSort(dto.getSort() == null ? exist.getSort() : dto.getSort());
        // assessIndicatorMapper.update(exist);
        // return exist.getId();
        exist.setParentId(dto.getParentId());
        exist.setName(dto.getName());
        exist.setCode(dto.getCode());
        exist.setLevel(level);
        exist.setMaxScore(dto.getMaxScore());
        exist.setSort(dto.getSort() == null ? exist.getSort() : dto.getSort());
        assessIndicatorMapper.update(exist);
        return exist.getId();
    }

    // ============================================================
    // 方法 3：indicatorDelete —— 删除（双重引用保护）
    // ============================================================
    // 【知识点：删除的三重防御】存在性 → 引用保护 → 软删。
    // 引用保护有两个方向：①被方案引用（countRefInSchemes>0，删了权重悬空）；
    // ②有孩子（维度下还有叶子，删了叶子成孤儿）。注意 ② 用 findAll 内存过滤——
    // 指标库小，不值得为它写一条 EXISTS SQL（YAGNI：不要为不会发生的量级优化）。
    @Override
    @Transactional
    public void indicatorDelete(Long id) {

        // ── ① 角色闸 + 存在性 ────────────────────────────────────
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "指标维护由院长操作");
        // if (assessIndicatorMapper.findById(id) == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "指标不存在: id=" + id);
        // }
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "指标维护由院长操作");
        // （核对修复：原误写成 assessSchemeMapper——查的是方案表，指标存在性判错对象）
        if (assessIndicatorMapper.findById(id) == null){
            throw new BusinessException(ErrorCode.NOT_FOUND, "指标不存在: id=" + id);
        }

        // ── ② 引用保护一：被方案选用禁删 ────────────────────────
        // if (assessIndicatorMapper.countRefInSchemes(id) > 0) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "该指标已被测评方案引用，禁止删除");
        // }
        if (assessIndicatorMapper.countRefInSchemes(id) > 0){
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该指标已被测评方案引用，禁止删除");
        }

        // ── ③ 引用保护二：有子指标禁删 ──────────────────────────
        // boolean hasChildren = assessIndicatorMapper.findAll().stream()
        //         .anyMatch(i -> id.equals(i.getParentId()));
        boolean hasChildren = assessIndicatorMapper.findAll().stream()
                .anyMatch(i -> id.equals(i.getParentId()));
        // if (hasChildren) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "该维度下仍有子指标，禁止删除");
        // }
        if (hasChildren){
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该维度下仍有子指标，禁止删除");
        }

        // ── ④ 软删 ────────────────────────────────────────────────
        // assessIndicatorMapper.softDeleteById(id);
        assessIndicatorMapper.softDeleteById(id);
    }

    // ============================================================
    // 方法 4：schemePage —— 方案分页（第 43 课起带学院范围）
    // ============================================================
    // 【知识点：范围跟着数据语义走】第 23 课时方案=全院统一规则，人人可见；
    // 第 43 课"方案院级化"后方案成为本院资产（谁维护、谁打分、谁出结果都在本院内），
    // "有哪些方案"对别院就不再是公共信息 → 列表要收范围了。
    // 口径统一收进内部字段 filterCollegeId（@ignore 前端不可传）：
    //   admin=系统兜底不过滤（置 null，防篡改）；其他角色=账号归属学院；
    //   拿不到学院 → -1 恒不匹配（踩坑 #22，参照 OrgServiceImpl 的空范围写法）。
    //   学生账号的 college_id 已由第 30 课"档案→班级→学院"同步，天然本院。
    @Override
    public PageResult<AssessSchemeVO> schemePage(AssessSchemeQuery query) {

        // ── ① 学院范围（第 43 课：方案院级化）────────────────────
        // 无论前端传什么都不信：该字段是内部字段不是筛选框，Service 无条件覆盖
        // （admin 也强制置 null，杜绝拿 filterCollegeId 探测别院方案的口子）。
        // if (!roles.contains("admin")) { query.setFilterCollegeId(myCollegeIdOrNone()); }
        // else { query.setFilterCollegeId(null); }
        List<String> roles = sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
        query.setFilterCollegeId(roles.contains("admin") ? null : myCollegeIdOrNone());

        // ── ② 分页兜底 + 偏移量（全项目统一口径，闭眼写）──────
        // if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        // if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        // if (query.getPageSize() > 100) query.setPageSize(100);
        // query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // （核对修复三处：① 条件应为 getPageNum()<1（原写成 getPageSize()，pageSize=null 时 NPE）；
        //   ② offset 公式应基于 pageNum（原写成 getOffset()+1，首次为 null 直接 NPE）；
        //   ③ (pageNum-1) 必须强转 long——两个 int 相乘在大页码时会溢出成负数）
        if (query.getPageNum() == null || query.getPageNum() < 1){
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100){
            query.setPageSize(100);
        }
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        // ── ③ 总数 + 当前页 + 实体转 VO ─────────────────────────
        // indicatorCount 已由 XML 相关子查询带出（SELECT 里嵌 SELECT，每行算一次）；
        // collegeName 由 XML LEFT JOIN edu_college 带出（第 43 课）；
        // statusText 用枚举静态工厂 of() 翻译——code 进库、text 出库。
        // long total = assessSchemeMapper.findCountByQuery(query);
        long total = assessSchemeMapper.findCountByQuery(query);
        // List<AssessSchemeVO> records = assessSchemeMapper.findByQuery(query).stream()
        //         .map(s -> {
        //             AssessSchemeVO vo = new AssessSchemeVO();
        //             vo.setId(s.getId());
        //             vo.setName(s.getName());
        //             vo.setCollegeId(s.getCollegeId());         // 第 43 课：方案院级化
        //             vo.setCollegeName(s.getCollegeName());
        //             vo.setAcademicYear(s.getAcademicYear());
        //             vo.setTerm(s.getTerm());
        //             vo.setStatus(s.getStatus());
        //             vo.setStatusText(AssessSchemeStatus.of(s.getStatus()).getText());
        //             vo.setStartDate(s.getStartDate());
        //             vo.setEndDate(s.getEndDate());
        //             vo.setIndicatorCount(s.getIndicatorCount());
        //             vo.setCreateTime(s.getCreateTime());
        //             return vo;
        //         }).toList();
        // return new PageResult<>(total, records);
        List<AssessSchemeVO> records = assessSchemeMapper.findByQuery(query).stream()
                .map(s -> {
                    AssessSchemeVO vo = new AssessSchemeVO();
                    vo.setId(s.getId());
                    vo.setName(s.getName());
                    vo.setCollegeId(s.getCollegeId());         // 【第 43 课】方案院级化：列表回显归属学院
                    vo.setCollegeName(s.getCollegeName());
                    vo.setAcademicYear(s.getAcademicYear());
                    vo.setTerm(s.getTerm());
                    vo.setStatus(s.getStatus());
                    vo.setStatusText(AssessSchemeStatus.of(s.getStatus()).getText());
                    vo.setStartDate(s.getStartDate());
                    vo.setEndDate(s.getEndDate());
                    vo.setIndicatorCount(s.getIndicatorCount());
                    vo.setCreateTime(s.getCreateTime());
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 方法 5：schemeCreate —— 建方案（事务双写：方案 + 权重）
    // ============================================================
    // 【知识点：@Transactional 的"双写"】方案行和 N 行权重必须同时成功——
    // 没有事务时：方案插成功、权重批量插失败 → 一个没有指标的空方案留在库里，
    // 启用校验（权重和=100）会拦住它，但脏数据已经产生。事务把两步绑定成一个原子操作。
    //
    // 【第 43 课：归属学院谁说了算】教师（dean/secretary 口径）强制写自己账号的
    // sys_user.college_id——**能从登录态推导的字段绝不信任入参**（与 indicatorSave 的
    // level 由 parentId 推导同一思想）；admin=系统兜底，没有"本院"可推，必须显式传
    // collegeId（缺失 400"请选择归属学院"）。其他角色到不了这里（角色闸先拦，现状不动）。
    @Override
    @Transactional
    public Long schemeCreate(AssessSchemeCreate dto) {

        // ── ① 角色闸：方案管理仅 dean ────────────────────────────
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "方案管理由院长操作");
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "方案管理由院长操作");

        // ── ② 归属学院判定（第 43 课：方案院级化）────────────────
        // admin 必传 collegeId；教师侧忽略入参、强制本院（推不出学院 400，绝不落成"全院通用"）。
        // if (roles.contains("admin")) {
        //     if (dto.getCollegeId() == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择归属学院");
        //     collegeId = dto.getCollegeId();
        // } else {
        //     collegeId = myCollegeIdOrNone();
        //     if (collegeId == EMPTY_SCOPE) throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法确定方案归属");
        // }
        List<String> roles = sysUserService.findRoleCodes(userId);
        Long collegeId;
        if (roles.contains("admin")) {
            if (dto.getCollegeId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择归属学院");
            }
            collegeId = dto.getCollegeId();
        } else {
            collegeId = myCollegeIdOrNone();
            if (collegeId == EMPTY_SCOPE) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法确定方案归属");
            }
        }

        // ── ③ 日期先后（窗口期合法性）────────────────────────────
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分截止日期不能早于开始日期");
        }

        // ── ④ 落方案（初始=草稿）─────────────────────────────────
        // 注意 status 固定写 DRAFT——新建的方案永远是草稿，启用是独立动作（状态机语义）。
        // AssessScheme scheme = new AssessScheme();
        // scheme.setName(dto.getName());
        // scheme.setAcademicYear(dto.getAcademicYear());
        // scheme.setTerm(dto.getTerm());
        // scheme.setStatus(AssessSchemeStatus.DRAFT.getCode());
        // scheme.setStartDate(dto.getStartDate());
        // scheme.setEndDate(dto.getEndDate());
        // scheme.setCollegeId(collegeId);   // 第 43 课：方案院级化，归属学院随实体落库
        // scheme.setCreateTime(LocalDateTime.now());
        // assessSchemeMapper.insert(scheme);
        AssessScheme scheme = new AssessScheme();
        scheme.setName(dto.getName());
        scheme.setAcademicYear(dto.getAcademicYear());
        scheme.setTerm(dto.getTerm());
        scheme.setStatus(AssessSchemeStatus.DRAFT.getCode());
        scheme.setStartDate(dto.getStartDate());
        scheme.setEndDate(dto.getEndDate());
        scheme.setCollegeId(collegeId);                        // 【第 43 课】方案院级化：本院/指定学院落库
        scheme.setCreateTime(LocalDateTime.now());
        assessSchemeMapper.insert(scheme);

        // ── ⑤ 批量落权重（同事务）────────────────────────────────
        saveWeights(scheme.getId(), dto.getIndicators());
        return scheme.getId();
    }

    // ============================================================
    // 方法 6：schemeUpdate —— 编辑（仅草稿；清旧重建）
    // ============================================================
    // 【知识点：中间表的编辑模式】权重行没有"逐行 update"的价值——
    // 用户在前端改权重是"整批重新勾选"，最自然的模型是 deleteBySchemeId + insertBatch
    // （先删后插 = 替换语义）。对比：学生档案的编辑是 update（单行、字段级）。
    // **集合型数据用替换，单实体用更新**——这是两种编辑模式的选择标准。
    // 【第 43 课】编辑先过"本院"闸（requireSchemeInCollege，跨院按 404 防探测）；
    // 入参 dto.collegeId 在此被忽略——归属学院建定时定死，编辑不换爹。
    @Override
    @Transactional
    public void schemeUpdate(Long id, AssessSchemeCreate dto) {

        // ── ① 角色闸 + 存在性 + 本院（第 43 课）─────────────────
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "方案管理由院长操作");
        // AssessScheme scheme = requireSchemeInCollege(id);
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "方案管理由院长操作");
        AssessScheme scheme = requireSchemeInCollege(id);

        // ── ② 仅草稿可编辑 ────────────────────────────────────────
        // 【知识点：为什么启用后禁改】启用瞬间权重就成了"已打分学生"的计分规则——
        // 之后改权重 = 事后改卷面分值，对已按旧规则打分的人不公平。规则一旦生效即冻结，
        // 这是"程序正义"在数据层的体现（和法律不溯及既往同理）。
        // if (scheme.getStatus() != AssessSchemeStatus.DRAFT.getCode()) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿状态的方案可以编辑");
        // }
        if (scheme.getStatus() != AssessSchemeStatus.DRAFT.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿状态的方案可以编辑");
        }

        // ── ③ 日期先后 ────────────────────────────────────────────
        // （核对修复：原误校验库里旧日期 scheme.getXxx()——应校验【入参新日期】dto.getXxx()，
        //   否则把"截止早于开始"的非法新日期写进库畅通无阻）
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分截止日期不能早于开始日期");
        }

        // ── ④ 改基本信息 + 清旧权重重建 ──────────────────────────
        // scheme.setName(dto.getName());
        scheme.setName(dto.getName());
        // scheme.setAcademicYear(dto.getAcademicYear());
        scheme.setAcademicYear(dto.getAcademicYear());
        // scheme.setTerm(dto.getTerm());
        scheme.setTerm(dto.getTerm());
        // scheme.setStartDate(dto.getStartDate());
        scheme.setStartDate(dto.getStartDate());
        // scheme.setEndDate(dto.getEndDate());
        scheme.setEndDate(dto.getEndDate());
        // assessSchemeMapper.update(scheme);
        assessSchemeMapper.update(scheme);
        // assessSchemeIndicatorMapper.deleteBySchemeId(id);
        assessSchemeIndicatorMapper.deleteBySchemeId(id);
        // saveWeights(id, dto.getIndicators());
        saveWeights(id, dto.getIndicators());
    }

    // ============================================================
    // 方法 7：schemeIndicators —— 权重明细（编辑回显 + 打分面板取指标）
    // ============================================================
    // 【第 43 课】权重明细是方案的"单查"入口——学生打分面板也走这里，
    // 因此同样先断言本院（admin 放行，跨院 404 防探测）：别院的方案对本院就是"不存在"。
    @Override
    public List<AssessSchemeVO.IndicatorWeightVO> schemeIndicators(Long schemeId) {

        // ── ① 方案存在性 + 本院断言（第 43 课）───────────────────
        // requireSchemeInCollege(schemeId);
        requireSchemeInCollege(schemeId);

        // ── ② 权重行 JOIN 指标名 ─────────────────────────────────
        // 中间表只有 id 没有名称——逐行查指标名转 VO。
        // 【知识点：N+1 的例外】这里循环里查 findById 是"真·小 N"（方案最多十几个指标），
        // 教学上保留循环查（能看清 JOIN 的手工版）；性能敏感处应改 XML 一次 JOIN。
        // return assessSchemeIndicatorMapper.findBySchemeId(schemeId).stream()
        //         .map(si -> {
        //             AssessSchemeVO.IndicatorWeightVO vo = new AssessSchemeVO.IndicatorWeightVO();
        //             vo.setIndicatorId(si.getIndicatorId());
        //             AssessIndicator indicator = assessIndicatorMapper.findById(si.getIndicatorId());
        //             vo.setIndicatorName(indicator == null ? "未知指标" : indicator.getName());
        //             vo.setIndicatorCode(indicator == null ? "-" : indicator.getCode());
        //             vo.setWeight(si.getWeight());
        //             return vo;
        //         }).toList();
        return assessSchemeIndicatorMapper.findBySchemeId(schemeId).stream()
                .map(si -> {
                    AssessSchemeVO.IndicatorWeightVO vo = new AssessSchemeVO.IndicatorWeightVO();
                    vo.setIndicatorId(si.getIndicatorId());
                    AssessIndicator indicator = assessIndicatorMapper.findById(si.getIndicatorId());
                    vo.setIndicatorName(indicator == null ? "未知指标" : indicator.getName());
                    vo.setIndicatorCode(indicator == null ? "-" : indicator.getCode());
                    vo.setWeight(si.getWeight());
                    return vo;
                }).toList();
    }

    // ============================================================
    // 方法 8：schemeEnable —— 启用（权重和=100 是灵魂校验）
    // ============================================================
    // 【知识点：跨行规则为什么在 Service 不在 DTO】
    // DTO 校验注解（@Min/@Max）只能校验【单字段】——"三个 weight 加起来=100"
    // 是跨多行的规则，注解表达式写不了。凡是"集合内部的一致性"都归 Service：
    // 这也是校验分层的分界线——注解管格式，Service 管业务。
    @Override
    @Transactional
    public void schemeEnable(Long id) {

        // ── ① 角色闸 + 存在性 + 本院（第 43 课）─────────────────
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "方案管理由院长操作");
        // AssessScheme scheme = requireSchemeInCollege(id);
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "方案管理由院长操作");
        AssessScheme scheme = requireSchemeInCollege(id);

        // ── ② 状态机：草稿 → 启用 ────────────────────────────────
        // AssessSchemeStatus current = AssessSchemeStatus.of(scheme.getStatus());
        // if (!current.canTransitTo(AssessSchemeStatus.ENABLED)) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST,
        //             "状态流转不合法: " + current.getText() + " -> " + AssessSchemeStatus.ENABLED.getText());
        // }
        AssessSchemeStatus current = AssessSchemeStatus.of(scheme.getStatus());
        if (!current.canTransitTo(AssessSchemeStatus.ENABLED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "状态流转不合法: " + current.getText() + " -> " + AssessSchemeStatus.ENABLED.getText());
        }

        // ── ③ 权重和 = 100 ────────────────────────────────────────
        // 【知识点：BigDecimal 比较用 compareTo】sumWeight 返回的是 DECIMAL 聚合值，
        // 与 100 比较必须 compareTo()==0——equals 会因 scale 差异误判（见类头铁律一）。
        // BigDecimal sum = assessSchemeIndicatorMapper.sumWeightBySchemeId(id);
        // if (sum == null || sum.compareTo(BigDecimal.valueOf(100)) != 0) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST,
        //             "权重之和必须等于 100，当前为: " + (sum == null ? "0" : sum.toPlainString()));
        // }
        BigDecimal sum = assessSchemeIndicatorMapper.sumWeightBySchemeId(id);
        if (sum == null || sum.compareTo(BigDecimal.valueOf(100)) != 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "权重之和必须等于 100，当前为: " + (sum == null ? "0" : sum.toPlainString()));
        }

        // ── ④ 截止日不早于今天 ──────────────────────────────────
        // 允许"截止日=今天"（当天启用当天截止，明天可计算）——状态机闭环需要；
        // 若禁过去日期，就永远造不出"已截止待计算"的方案。拦过期打分是 scoreSubmit 的职责。
        // if (scheme.getEndDate().isBefore(LocalDate.now())) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "打分截止日期早于今天，不能启用");
        // }
        if (scheme.getEndDate().isBefore(LocalDate.now())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分截止日期早于今天，不能启用");
        }

        // ── ⑤ 落状态（H-13：CAS，带读取时的状态做前置条件）─────────
        // 原来是无前置 UPDATE：并发下两个请求都通过 ② 的状态机检查，
        // 后写者覆盖先写者（可能把已锁定又"启用"回去）。0 行 = 状态已被并发改动。
        int rows = assessSchemeMapper.updateStatusIf(id, current.getCode(), AssessSchemeStatus.ENABLED.getCode());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
    }

    // ============================================================
    // 方法 9：schemeCalculate —— 计算与排名（本课核心，最长的手）
    // ============================================================
    // 【知识点：批量计算的设计骨架】
    // 原则一：先取数后计算——所有查询在循环【外】，循环里只有纯内存运算。
    //         循环里查库 = N+1（100 学生 × 3 指标 = 300 次 DB 往返）。
    // 原则二：计算幂等——先 deleteBySchemeId 清旧再算，重跑结果一致（不怕重试）。
    // 原则三：事务包裹——清旧/算分/落库三步一个事务，中途炸则回滚，不留半成品。
    @Override
    @Transactional
    public void schemeCalculate(Long id) {

        // ── ① 角色闸 + 存在性 + 本院 + 状态（启用中才可计算）────
        // 【第 43 课】计算是方案级写动作——先过本院闸，别院的方案 id 直接 404。
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "计算由院长执行");
        AssessScheme scheme = requireSchemeInCollege(id);
        if (scheme.getStatus() != AssessSchemeStatus.ENABLED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有启用中的方案可以计算");
        }

        // ── ② 截止日（含当天）后才能计算 ────────────────────────
        // 打分窗口校验是"今天 > 截止日"（当天还能打），计算校验是"今天 >= 截止日"——
        // 两个口径刻意差一天：截止日当天先打分、后计算；次日起只能计算。
        // if (LocalDate.now().isBefore(scheme.getEndDate())) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "打分尚未截止，不能计算");
        // }
        if (LocalDate.now().isBefore(scheme.getEndDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分尚未截止，不能计算");
        }

        // ── ③ 取数：权重 + 全部打分（各一次）───────────────────
        // List<AssessSchemeIndicator> weights = assessSchemeIndicatorMapper.findBySchemeId(id);
        // List<AssessRecord> records = assessRecordMapper.findByScheme(id);
        // if (weights.isEmpty()) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "方案未配置指标，无法计算");
        // }
        List<AssessSchemeIndicator> weights = assessSchemeIndicatorMapper.findBySchemeId(id);
        List<AssessRecord> records = assessRecordMapper.findByScheme(id);
        if (weights.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "方案未配置指标，无法计算");
        }

        // ── ④ 按学生分组 → 逐生算加权总分 ────────────────────────
        // 两层分组：外层 学生 → records；内层 学生records → 指标 → records。
        // 指标得分 = 三类评分的算术平均（缺的角色不计入平均——2 人评就除 2）；
        // 总分 = Σ(平均 × 权重/100)。中间精度 4 位，最后 setScale(2) 收敛。
        // 【翻车高发】divide 不带 scale 抛异常；中间就舍成 2 位会累积误差。
        // Map<Long, List<AssessRecord>> byStudent = records.stream()
        //         .collect(Collectors.groupingBy(AssessRecord::getStudentId));
        // List<CalcRow> rows = new ArrayList<>();
        // for (Map.Entry<Long, List<AssessRecord>> entry : byStudent.entrySet()) {
        //     Long studentId = entry.getKey();
        //     Map<Long, List<AssessRecord>> byIndicator = entry.getValue().stream()
        //             .collect(Collectors.groupingBy(AssessRecord::getIndicatorId));
        //     BigDecimal total = BigDecimal.ZERO;
        //     for (AssessSchemeIndicator w : weights) {
        //         List<AssessRecord> indicatorRecords = byIndicator.get(w.getIndicatorId());
        //         if (indicatorRecords == null || indicatorRecords.isEmpty()) {
        //             continue;   // 该指标无人打分：不计入（缺项=放弃该指标分）
        //         }
        //         BigDecimal sum = BigDecimal.ZERO;
        //         for (AssessRecord r : indicatorRecords) {
        //             sum = sum.add(r.getScore());
        //         }
        //         BigDecimal avg = sum.divide(BigDecimal.valueOf(indicatorRecords.size()), 2, RoundingMode.HALF_UP);
        //         total = total.add(avg.multiply(w.getWeight())
        //                 .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        //     }
        //     total = total.setScale(2, RoundingMode.HALF_UP);
        //     StuStudent student = stuStudentService.findByIdAny(studentId);
        //     if (student == null || student.getClassId() == null) {
        //         continue;   // 档案缺失/未分班：无法定班级，跳过该生
        //     }
        //     EduClassVO clazz = eduClassService.findById(student.getClassId());
        //     if (clazz == null) {
        //         continue;
        //     }
        //     rows.add(new CalcRow(studentId, student.getClassId(), clazz.getCollegeId(), total));
        // }
        Map<Long, List<AssessRecord>> byStudent = records.stream()
                .collect(Collectors.groupingBy(AssessRecord::getStudentId));
        List<CalcRow> rows = new ArrayList<>();
        // 【第 36 课】批量取档案与班级，消除 2N 次查询：
        //   原来循环里对每个学生查一次档案 + 一次班级（500 人方案 = 1000 次串行往返，且这是同步 HTTP 请求）。
        //   档案一次 IN 查全建 Map；班级数量有限（几十个），用 Map 做请求内缓存，同一班级只查一次。
        Map<Long, StuStudent> studentById = stuStudentService.findByIds(new ArrayList<>(byStudent.keySet()))
                .stream().collect(Collectors.toMap(StuStudent::getId, st -> st, (a, b) -> a));
        Map<Long, EduClassVO> classById = new HashMap<>();
        for (Map.Entry<Long, List<AssessRecord>> entry : byStudent.entrySet()) {
            Long studentId = entry.getKey();
            Map<Long, List<AssessRecord>> byIndicator = entry.getValue().stream()
                    .collect(Collectors.groupingBy(AssessRecord::getIndicatorId));
            BigDecimal total = BigDecimal.ZERO;
            for (AssessSchemeIndicator w : weights) {
                List<AssessRecord> indicatorRecords = byIndicator.get(w.getIndicatorId());
                if (indicatorRecords == null || indicatorRecords.isEmpty()) {
                    continue;   // 该指标无人打分：不计入（缺项=放弃该指标分）
                }
                BigDecimal sum = BigDecimal.ZERO;
                for (AssessRecord r : indicatorRecords) {
                    sum = sum.add(r.getScore());
                }
                BigDecimal avg = sum.divide(BigDecimal.valueOf(indicatorRecords.size()), 2, RoundingMode.HALF_UP);
                total = total.add(avg.multiply(w.getWeight())
                        .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
            }
            total = total.setScale(2, RoundingMode.HALF_UP);
            StuStudent student = studentById.get(studentId);
            if (student == null || student.getClassId() == null) {
                continue;   // 档案缺失/未分班：无法定班级，跳过该生
            }
            // 班级查不到时 findById 抛 404 → 转成 null，保持原来"跳过该生"的语义（不中断整次计算）
            EduClassVO clazz = classById.computeIfAbsent(student.getClassId(), cid -> {
                try {
                    return eduClassService.findById(cid);
                } catch (BusinessException e) {
                    return null;
                }
            });
            if (clazz == null) {
                continue;
            }
            rows.add(new CalcRow(studentId, student.getClassId(), clazz.getCollegeId(), total));
        }

        // ── ⑤ 排名：班/院两轮分组降序 + 同分并列 ────────────────
        // rank() 是私有助手（已写好）——分组键分别是 classId/collegeId。
        // 同分并列算法见 rank() 的注释（1,1,3 式单遍扫描）。
        // rank(rows.stream().filter(r -> r.classId != null)
        //         .collect(Collectors.groupingBy(r -> r.classId)), true);
        // rank(rows.stream().filter(r -> r.collegeId != null)
        //         .collect(Collectors.groupingBy(r -> r.collegeId)), false);
        rank(rows.stream().filter(r -> r.classId != null)
                .collect(Collectors.groupingBy(r -> r.classId)), true);
        rank(rows.stream().filter(r -> r.collegeId != null)
                .collect(Collectors.groupingBy(r -> r.collegeId)), false);

        // ── ⑥ 清旧全量重算（幂等）→ 批量落库 ────────────────────
        // assessResultMapper.deleteBySchemeId(id);
        // if (!rows.isEmpty()) {
        //     List<AssessResult> results = new ArrayList<>(rows.size());
        //     for (CalcRow row : rows) {
        //         AssessResult result = new AssessResult();
        //         result.setSchemeId(id);
        //         result.setStudentId(row.studentId);
        //         result.setTotalScore(row.total);
        //         result.setClassRank(row.classRank);
        //         result.setCollegeRank(row.collegeRank);
        //         result.setStatus(AssessResultStatus.DRAFT.getCode());
        //         result.setCreateTime(LocalDateTime.now());
        //         results.add(result);
        //     }
        //     assessResultMapper.insertBatch(results);
        // }
        // log.info("方案[{}]计算完成：{} 名学生，结果已生成（草稿态）", id, rows.size());
        // 【第 35 课修正】清旧前必须守卫：已发布(1)/已公示(2) 是终态（AssessResultStatus 里 PUBLICIZED 没有出边），
        // 原实现无条件 DELETE 会把学生可见的已公示成绩清成草稿（终态逆流 + 数据丢失，且 award 跨模块取数被降级）。
        List<AssessResult> oldResults = assessResultMapper.findByScheme(id);
        boolean hasPublished = oldResults.stream()
                .anyMatch(r -> r.getStatus() != null && r.getStatus() > AssessResultStatus.DRAFT.getCode());
        if (hasPublished) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该方案存在已发布/已公示的成绩，禁止重新计算");
        }
        // 【H-14】读后删仍有 TOCTOU：读侧守卫通过后、DELETE 前若有人发布/公示，
        //   无条件 DELETE 会把已发布成绩抹掉。改成"只删草稿行"的条件删除，并核对影响行数：
        //   少于读取到的行数说明有行被并发改成已发布/已公示（或已被别处删除）→ 拒绝重算。
        int deleted = assessResultMapper.deleteBySchemeId(id, AssessResultStatus.DRAFT.getCode());
        if (deleted < oldResults.size()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "存在已发布/已公示成绩，禁止重新计算");
        }
        if (!rows.isEmpty()) {
            List<AssessResult> results = new ArrayList<>(rows.size());
            for (CalcRow row : rows) {
                AssessResult result = new AssessResult();
                result.setSchemeId(id);
                result.setStudentId(row.studentId);
                result.setTotalScore(row.total);
                result.setClassRank(row.classRank);
                result.setCollegeRank(row.collegeRank);
                result.setStatus(AssessResultStatus.DRAFT.getCode());
                result.setCreateTime(LocalDateTime.now());
                results.add(result);
            }
            assessResultMapper.insertBatch(results);
        }
        log.info("方案[{}]计算完成：{} 名学生，结果已生成（草稿态）", id, rows.size());
    }

    // ============================================================
    // 方法 10：schemeLock —— 锁定（封卷）
    // ============================================================
    @Override
    @Transactional
    public void schemeLock(Long id) {

        // ── ① 角色闸 + 存在性 + 本院（第 43 课）─────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "方案管理由院长操作");
        AssessScheme scheme = requireSchemeInCollege(id);

        // ── ② 状态机：启用 → 锁定 ────────────────────────────────
        AssessSchemeStatus current = AssessSchemeStatus.of(scheme.getStatus());
        if (!current.canTransitTo(AssessSchemeStatus.LOCKED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "状态流转不合法: " + current.getText() + " -> " + AssessSchemeStatus.LOCKED.getText());
        }

        // ── ③ 须已计算（没算过就锁 = 锁了个空方案）──────────────
        if (assessResultMapper.countBySchemeId(id) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "方案尚未计算，不能锁定");
        }

        // ── ④ 落状态（锁定后打分/重算全部冻结；H-13：CAS）──────────
        int rows = assessSchemeMapper.updateStatusIf(id, current.getCode(), AssessSchemeStatus.LOCKED.getCode());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
    }

    // ============================================================
    // 方法 11：scoreSubmit —— 打分提交（upsert 七步）
    // ============================================================
    // 【知识点：upsert 三段式】MyBatis 没有 ON DUPLICATE KEY UPDATE 的顺手写法，
    // 手工等价物 = findByUnique 判重 → 有 updateScore / 无 insert。
    // 并发双插的兜底是 DB 唯一键（uk_score 撞键抛 DuplicateKeyException）——
    // 这是"应用层判重 + 数据库层兜底"的双保险，与 party 建档同款。
    //
    // 【校验顺序有讲究】角色闸 → 方案状态/窗口 → 指标归属 → 学生范围 → 学院一致性
    // （第 43 课新增）→ 类型-角色匹配 → 满分 → upsert。原则：**便宜的先查，贵的后查；
    // 普遍的先拦（角色），特定的后拦（满分）**——让尽量多的非法请求死在第一步。
    @Override
    @Transactional
    public void scoreSubmit(AssessRecordCreate dto) {

        // ── ① 角色闸：打分三类人（dean 恒放行兜底）──────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "student_admin", "student"), "仅学生（自评）/辅导员/学生管理员可打分");

        // ── ② 方案启用中 + 窗口期内 ─────────────────────────────
        AssessScheme scheme = assessSchemeMapper.findById(dto.getSchemeId());
        if (scheme == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "测评方案不存在: id=" + dto.getSchemeId());
        }
        if (scheme.getStatus() != AssessSchemeStatus.ENABLED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "方案不在打分开放期（须为启用状态）");
        }
        LocalDate today = LocalDate.now();
        if (today.isBefore(scheme.getStartDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分尚未开始");
        }
        if (today.isAfter(scheme.getEndDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分已截止");
        }

        // ── ③ 指标属于该方案 ──────────────────────────────────────
        boolean inScheme = assessSchemeIndicatorMapper.findBySchemeId(dto.getSchemeId()).stream()
                .anyMatch(si -> si.getIndicatorId().equals(dto.getIndicatorId()));
        if (!inScheme) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该指标不属于此测评方案");
        }

        // ── ④ 学生存在 + 写路径数据范围复核 ──────────────────────
        StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + dto.getStudentId());
        }
        assertStudentInScope(userId, student.getId(), student.getUserId(), student.getClassId());

        // ── ④.5 学院一致性（第 43 课：打分跟着方案学院走）────────
        // 【知识点：范围校验补最后一块拼图】assertStudentInScope 管"操作人能不能碰这个学生"，
        // 但方案院级化后还差一问："这个学生该不该出现在这个学院的方案里？"
        // 前端下拉只会列本院启用方案，但 API 可以随便拼 schemeId——写路径必须自己守住。
        // 学生学院推导=班级→学院（班级异常/未分班按"不在范围内"处理，绝不放行）。
        if (!isStudentInSchemeCollege(student.getClassId(), scheme)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该生不在本方案的学院范围内");
        }

        // ── ⑤ 评分人类型与角色匹配 ──────────────────────────────
        // 第 29 课口径：学生管理员 = 学生（本人范围、只能自评）；只有教师侧可班评/辅导员评
        List<String> roles = sysUserService.findRoleCodes(userId);
        boolean teacherSide = roles.contains("dean") || roles.contains("counselor");
        if (!teacherSide && dto.getScorerType() != AssessScorerType.SELF.getCode()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "学生只能提交自评");
        }

        // ── ⑥ 分值不超指标满分 ────────────────────────────────────
        AssessIndicator indicator = assessIndicatorMapper.findById(dto.getIndicatorId());
        if (indicator == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "指标不存在: id=" + dto.getIndicatorId());
        }
        if (dto.getScore().compareTo(indicator.getMaxScore()) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "分值不能超过指标满分 " + indicator.getMaxScore().toPlainString());
        }

        // ── ⑦ upsert：查 → 有改分 / 无插入 ──────────────────────
        AssessRecord exist = assessRecordMapper.findByUnique(
                dto.getSchemeId(), dto.getStudentId(), dto.getIndicatorId(), dto.getScorerType());
        if (exist != null) {
            assessRecordMapper.updateScore(exist.getId(), dto.getScore(), dto.getRemark());
            return;
        }
        AssessRecord record = new AssessRecord();
        record.setSchemeId(dto.getSchemeId());
        record.setStudentId(dto.getStudentId());
        record.setIndicatorId(dto.getIndicatorId());
        record.setScorerType(dto.getScorerType());
        record.setScorerId(userId);
        record.setScore(dto.getScore());
        record.setRemark(dto.getRemark());
        record.setCreateTime(LocalDateTime.now());
        assessRecordMapper.insert(record);
    }

    // ============================================================
    // 方法 12：recordPanel —— 打分面板回显
    // ============================================================
    @Override
    public List<AssessRecord> recordPanel(Long schemeId, Long studentId) {

        // ── ① 方案存在性 + 本院断言（第 43 课；H-15 补闸）──────────
        // 原实现只查存在性、未过 requireSchemeInCollege——外院账号能读到别院方案的打分明细。
        // 换成 requireSchemeInCollege：跨院按 404 防探测（与不存在逐字一致），admin 放行。
        requireSchemeInCollege(schemeId);

        // ── ② 学生存在 + 数据范围复核（学生只能看自己）──────────
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + studentId);
        }
        Long userId = StpUtil.getLoginIdAsLong();
        assertStudentInScope(userId, student.getId(), student.getUserId(), student.getClassId());

        // ── ③ 返回该生该方案全部已有评分 ─────────────────────────
        return assessRecordMapper.findBySchemeAndStudent(schemeId, studentId);
    }

    // ============================================================
    // 方法 12.5：importRecords —— 打分模板导入（第 29 课整改 22）
    // ============================================================
    // 【知识点：逐行独立容错】坏行只记错误、不影响好行——与学生批量导入（第 10 课）同一套思路。
    // 因此本方法不加 @Transactional：每行自己的写操作独立提交，避免"一行失败全部回滚"。
    @Override
    public AssessImportResult importRecords(Long schemeId, InputStream inputStream) {

        // ── ① 角色闸：辅导员/学生管理员可导入（dean/admin 恒放行）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "仅辅导员可导入打分");

        // ── ② 方案存在 + 启用中 ────────────────────────────────────
        // 第 43 课"方案院级化"：先过整体归属闸再逐行导——跨院方案整体 404（防探测），
        // 否则会出现"整份 Excel 每行都是坏行"的无意义结果
        AssessScheme scheme = requireSchemeInCollege(schemeId);
        if (scheme.getStatus() != AssessSchemeStatus.ENABLED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有启用中的方案可以导入打分");
        }
        // 【第 36 课补】打分窗口期：与 scoreSubmit 同口径。
        // 原来导入只校验"方案启用中"，导致截止后仍能用 Excel 改分，重算后总分/排名跟着变。
        LocalDate importToday = LocalDate.now();
        if (importToday.isBefore(scheme.getStartDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分尚未开始");
        }
        if (importToday.isAfter(scheme.getEndDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打分已截止");
        }

        // ── ③ 读 Excel（EasyExcel 同步读，表头对应 AssessRecordImport 字段）──
        List<AssessRecordImport> rows = EasyExcel.read(inputStream)
                .head(AssessRecordImport.class).sheet().doReadSync();
        AssessImportResult result = new AssessImportResult();
        result.setTotal(rows.size());

        // ── ④ 指标编码 → 叶子指标：小表一次查全建 Map（避免逐行查库 N+1）──
        Map<String, AssessIndicator> indicatorByCode = assessIndicatorMapper.findAll().stream()
                .filter(i -> i.getLevel() != null && i.getLevel() == 2)
                .collect(Collectors.toMap(AssessIndicator::getCode, i -> i, (a, b) -> a));

        // 【第 36 课补】本方案的指标 ID 集合：导入的指标必须属于该方案
        // （否则会把别的方案的分写进本方案，重算时污染总分）
        var schemeIndicatorIds = assessSchemeIndicatorMapper.findBySchemeId(schemeId).stream()
                .map(si -> si.getIndicatorId())
                .collect(Collectors.toSet());

        // 【第 36 课】学号 → 档案 一次查全建 Map：原来循环里逐行 findByStudentNo，
        // 5000 行就是 5000 次往返（加上查重与写入共 3N 次，容易撞前端 30s 超时）。
        List<String> importStudentNos = rows.stream()
                .map(r -> r.getStudentNo() == null ? null : r.getStudentNo().trim())
                .filter(no -> no != null && !no.isEmpty())
                .distinct()
                .collect(Collectors.toList());
        Map<String, AssessImportStudent> studentByNo = importStudentNos.isEmpty()
                ? Map.of()
                : assessRecordMapper.findStudentsByNos(importStudentNos).stream()
                        .collect(Collectors.toMap(AssessImportStudent::getStudentNo, s -> s, (a, b) -> a));

        // ── ⑤ 逐行 upsert ─────────────────────────────────────────
        for (int i = 0; i < rows.size(); i++) {
            AssessRecordImport row = rows.get(i);
            int lineNo = i + 2;   // Excel 第 1 行是表头
            try {
                String studentNo = row.getStudentNo() == null ? null : row.getStudentNo().trim();
                AssessImportStudent student = studentByNo.get(studentNo);
                if (student == null) {
                    throw new BusinessException("学号不存在: " + row.getStudentNo());
                }
                // 【第 36 课补】写路径数据范围复核：辅导员只能给本班学生导入打分
                // （与 scoreSubmit 第 ④ 步同款；越班的行按"坏行"记录，不中断整份导入）
                assertStudentInScope(userId, student.getId(), student.getUserId(), student.getClassId());
                // 【第 43 课补】学院一致性：学生学院==方案学院（与 scoreSubmit 第 ④.5 步同款；
                // 学院列由 findStudentsByNos JOIN 带出，逐行不匹配按坏行记录）
                if (student.getCollegeId() == null || !student.getCollegeId().equals(scheme.getCollegeId())) {
                    throw new BusinessException("该生不在本方案的学院范围内");
                }
                String code = row.getIndicatorCode() == null ? null : row.getIndicatorCode().trim();
                AssessIndicator indicator = indicatorByCode.get(code);
                if (indicator == null) {
                    throw new BusinessException("指标编码不存在: " + row.getIndicatorCode());
                }
                // 【第 36 课补】指标必须属于本方案
                if (!schemeIndicatorIds.contains(indicator.getId())) {
                    throw new BusinessException("该指标不属于此测评方案: " + row.getIndicatorCode());
                }
                int scorerType = parseScorerType(row.getScorerTypeText());
                // 【第 36 课补】评分人类型与角色匹配：导入方是辅导员（教师侧），
                // 不能代学生提交"自评"——否则任何人都能用一张 Excel 伪造全班自评成绩。
                if (scorerType == AssessScorerType.SELF.getCode()) {
                    throw new BusinessException("导入不支持自评（自评须由学生本人在打分页提交）");
                }
                if (row.getScore() == null) {
                    throw new BusinessException("分值不能为空");
                }
                if (row.getScore().compareTo(BigDecimal.ZERO) < 0
                        || row.getScore().compareTo(indicator.getMaxScore()) > 0) {
                    throw new BusinessException("分值必须在 0~" + indicator.getMaxScore().toPlainString() + " 之间");
                }

                // 第 36 课：查重 + 写入压成一条 upsert（uk_score 兜底），每行少一次往返
                AssessRecord record = new AssessRecord();
                record.setSchemeId(schemeId);
                record.setStudentId(student.getId());
                record.setIndicatorId(indicator.getId());
                record.setScorerType(scorerType);
                record.setScorerId(userId);
                record.setScore(row.getScore());
                record.setRemark(row.getRemark());
                record.setCreateTime(LocalDateTime.now());
                assessRecordMapper.upsertScore(record);
                result.setSuccess(result.getSuccess() + 1);
            } catch (BusinessException e) {
                result.setFail(result.getFail() + 1);
                result.getErrors().add("第 " + lineNo + " 行：" + e.getMessage());
            } catch (Exception e) {
                result.setFail(result.getFail() + 1);
                result.getErrors().add("第 " + lineNo + " 行：数据格式错误");
            }
        }
        log.info("用户[{}] 方案[{}] 导入打分：总 {} 成功 {} 失败 {}",
                userId, schemeId, result.getTotal(), result.getSuccess(), result.getFail());
        return result;
    }

    /** 评分人类型解析：支持中文（自评/班评/辅导员评）与数字（1/2/3） */
    private int parseScorerType(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("评分人类型不能为空");
        }
        return switch (text.trim()) {
            case "1", "自评" -> AssessScorerType.SELF.getCode();
            case "2", "班评" -> AssessScorerType.CLASS.getCode();
            case "3", "辅导员评", "辅导员" -> AssessScorerType.COUNSELOR.getCode();
            default -> throw new BusinessException("评分人类型只能是 自评/班评/辅导员评 或 1/2/3");
        };
    }

    // ============================================================
    // 方法 13：resultPage —— 结果分页（数据范围 + 学生可见性）
    // ============================================================
    // 【知识点：publishedOnly 的门道】学生查结果是"查自己的定稿"——
    // 草稿态（未发布）的成绩外露会造成焦虑/误读（后面还要改），所以学生视图
    // 额外拼 status>=1 条件。**同一张表对不同角色暴露不同行集**——
    // 这就是数据权限的完整含义：行级（范围）+ 值级（状态）双层过滤。
    @Override
    public PageResult<AssessResultVO> resultPage(AssessResultQuery query) {

        // ── ① 数据范围（applyScope 私有助手）───────────────────
        applyScope(query);

        // ── ② 空范围守卫（辅导员没带班 → 空页；空范围≠全范围）───
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }

        // ── ③ 分页兜底 + 偏移量 ──────────────────────────────────
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        // ── ④ 总数 + 当前页 + 文案翻译 ───────────────────────────
        long total = assessResultMapper.findCountByQuery(query);
        List<AssessResultVO> records = assessResultMapper.findByQuery(query).stream()
                .peek(vo -> vo.setStatusText(AssessResultStatus.of(vo.getStatus()).getText()))
                .toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 方法 14：resultPublish —— 发布（方案级批量）
    // ============================================================
    // 【知识点：方案级批量更新】发布不是"逐行 update"——
    // updateStatusByScheme 一条 UPDATE ... WHERE scheme_id=? AND status=0 搞定全部行。
    // 判断"这次发布有没有实际生效"看返回的受影响行数：0 行说明没有草稿态结果可发。
    // int updated 的用法在很多模块都有（如 handleAppeal 的联动决定状态机）。
    @Override
    @Transactional
    public void resultPublish(Long schemeId) {

        // ── ① 角色闸：发布/公示 书记（dean 恒放行）───────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "结果发布由书记/院长操作");

        // ── ② 方案存在性 + 本院（第 43 课）+ 已计算 ──────────────
        // 发布是方案级写动作：别院的方案对本院"不存在"（防探测 404）。
        requireSchemeInCollege(schemeId);
        if (assessResultMapper.countBySchemeId(schemeId) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "方案尚未计算，没有可发布的结果");
        }

        // ── ③ 方案级批量推进：草稿(0) → 已发布(1) ────────────────
        int updated = assessResultMapper.updateStatusByScheme(schemeId,
                AssessResultStatus.DRAFT.getCode(), AssessResultStatus.PUBLISHED.getCode());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有待发布的结果（可能已发布）");
        }
    }

    // ============================================================
    // 方法 15：resultPublicize —— 公示（终态）
    // ============================================================
    @Override
    @Transactional
    public void resultPublicize(Long schemeId) {

        // ── ① 角色闸：同发布 ──────────────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "结果公示由书记/院长操作");

        // ── ② 方案存在性 + 本院（第 43 课，防探测 404）───────────
        requireSchemeInCollege(schemeId);

        // ── ③ 方案级批量推进：已发布(1) → 已公示(2)；终态 ────────
        int updated = assessResultMapper.updateStatusByScheme(schemeId,
                AssessResultStatus.PUBLISHED.getCode(), AssessResultStatus.PUBLICIZED.getCode());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有待公示的结果（须先发布）");
        }
    }

    // ============================================================
    // 方法 15：findResult —— 跨模块资格校验入口（第 25 课为 award 开放）
    // ============================================================
    @Override
    public AssessResult findResult(Long schemeId, Long studentId) {

        // ── 单表主键查询，无权限闸 ────────────────────────────────
        // 【知识点】这是"模块内部能力对外暴露"的方法，不做角色校验——
        // 调用方（award 的 Service）已经在自己的权限管道里校验过"谁能发起评奖"，
        // 这里再做一次角色闸属于重复；但**数据范围**的复核仍由调用方负责
        // （award 用它时已确认该生在自己的范围里）。
        // 跨模块方法只做"取数"，不做"鉴权"——职责边界清晰，避免两处规则打架。
        return assessResultMapper.findBySchemeAndStudent(schemeId, studentId);
    }

    @Override
    public List<AssessResult> findResults(Long schemeId) {

        // ── 批量取数：一次查全方案结果（调用方在内存建 Map 用）────────
        // 【知识点】跨模块接口同时提供"单个"和"批量"两个版本是常见做法：
        // 单个用于资格校验（一次只问一个学生），批量用于排序/统计（一次问一整个方案）。
        // 只给单个版会逼调用方循环调用 → N+1；只给批量版又会让单查场景白拉全表。
        return assessResultMapper.findByScheme(schemeId);
    }

    // ============================================================
    // 私有助手（已写好，读懂即可，不用写——第三轮出现的同构零件）
    // ============================================================

    /** 方案权重行批量落库（建/编辑共用；同事务） */
    private void saveWeights(Long schemeId, List<AssessSchemeCreate.IndicatorWeight> indicators) {
        // 【C-03 服务端兜底】DTO 的 @Valid 只在 Controller @Valid 生效时才级联；
        //   Service 被直接调用或注解漏配时，权重仍可能 null/<=0，指标也可能是失效/一级维度。
        //   这里再兜一层：权重必须 >0，indicatorId 必须是存在的 level==2 叶子指标。
        if (indicators == null || indicators.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "至少配置一个指标");
        }
        Map<Long, Integer> levelById = assessIndicatorMapper.findAll().stream()
                .collect(Collectors.toMap(AssessIndicator::getId, AssessIndicator::getLevel, (a, b) -> a));
        List<AssessSchemeIndicator> list = new ArrayList<>(indicators.size());
        for (AssessSchemeCreate.IndicatorWeight iw : indicators) {
            if (iw.getWeight() == null || iw.getWeight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "权重必须大于 0");
            }
            Integer level = iw.getIndicatorId() == null ? null : levelById.get(iw.getIndicatorId());
            if (level == null || level != 2) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "指标不存在或不是二级叶子指标: id=" + iw.getIndicatorId());
            }
            AssessSchemeIndicator si = new AssessSchemeIndicator();
            si.setSchemeId(schemeId);
            si.setIndicatorId(iw.getIndicatorId());
            si.setWeight(iw.getWeight());
            list.add(si);
        }
        assessSchemeIndicatorMapper.insertBatch(list);
    }

    // ---------- 第 43 课"方案院级化"新增零件（口径参照 OrgServiceImpl） ----------

    /**
     * 当前登录账号的归属学院；未归属落 -1（空范围恒不匹配，绝不放行为"全部"——踩坑 #22）。
     * 教师按用户管理里的学院；学生账号的 college_id 已由第 30 课"档案→班级→学院"同步。
     */
    private Long myCollegeIdOrNone() {
        SysUser me = sysUserService.findById(StpUtil.getLoginIdAsLong());
        return me.getCollegeId() != null ? me.getCollegeId() : EMPTY_SCOPE;
    }

    /** 当前登录者是否 admin（系统兜底角色：方案全量放行，不加学院范围） */
    private boolean isAdminNow() {
        return sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong()).contains("admin");
    }

    /**
     * 方案存在性 + 本院断言（第 43 课）：admin 放行；跨院按 **404 防探测**处理——
     * 别院的方案对本院就是"不存在"，不能用 403/400 提示"该方案确实存在但你不配"（同 OrgServiceImpl.visibleCollege 口径）。
     * 所有"方案单查/启用/计算/锁定/发布/公示"等动作先过这道闸。
     */
    private AssessScheme requireSchemeInCollege(Long id) {
        AssessScheme scheme = assessSchemeMapper.findById(id);
        if (scheme == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "测评方案不存在: id=" + id);
        }
        if (!isAdminNow() && !myCollegeIdOrNone().equals(scheme.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "测评方案不存在: id=" + id);
        }
        return scheme;
    }

    /**
     * 学生学院 == 方案学院？（第 43 课打分一致性校验）
     * 学生学院推导链：班级 → edu_class.college_id；未分班/班级异常一律 false（绝不放行）。
     */
    private boolean isStudentInSchemeCollege(Long classId, AssessScheme scheme) {
        if (classId == null) {
            return false;
        }
        EduClassVO clazz;
        try {
            clazz = eduClassService.findById(classId);
        } catch (BusinessException e) {
            return false;   // 班级不存在/异常：按"不在范围"处理，让调用方统一报 400
        }
        return clazz != null && scheme.getCollegeId() != null
                && scheme.getCollegeId().equals(clazz.getCollegeId());
    }

    /** 角色闸：dean 恒放行（admin 只做系统管理，不参与业务） */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean") && !roles.contains(roleCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /** 多角色闸：dean 恒放行；命中任一角色即放行 */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;   // admin = 系统最高权限
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /**
     * 写路径数据范围复核：dean/书记本院、辅导员/学生管理员本班、学生本人（自评）。
     * 【H-15】跨院/非本人一律与"学生档案不存在"逐字一致地报 404（防存在性探测），不再返回 403。
     */
    private void assertStudentInScope(Long userId, Long studentId, Long studentUserId, Long classId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && classId != null) {
                EduClassVO clazz = eduClassService.findById(classId);
                if (clazz != null && me.getCollegeId().equals(clazz.getCollegeId())) return;
            }
        }
        if (roles.contains("counselor")) {
            if (classId != null && eduClassService.findClassIdsByCounselorId(userId).contains(classId)) return;
        }
        if (studentUserId.equals(userId)) return;
        throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + studentId);
    }

    /** 读路径数据范围：dean/书记本院 / 辅导员本班 / 学生（含学生管理员）本人（仅已发布） */
    private void applyScope(AssessResultQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(classScopeOrNone(userId));
            return;
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
        query.setPublishedOnly(true);
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * 【踩坑 #22 的"空范围 = 全范围"】XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 第 36 课：实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }

    /** 计算过程行载体：学生 → 总分/班级/学院/名次（不落库，算完即弃） */
    private static class CalcRow {
        final Long studentId;
        final Long classId;
        final Long collegeId;
        final BigDecimal total;
        Integer classRank;
        Integer collegeRank;

        CalcRow(Long studentId, Long classId, Long collegeId, BigDecimal total) {
            this.studentId = studentId;
            this.classId = classId;
            this.collegeId = collegeId;
            this.total = total;
        }

        BigDecimal getTotal() {
            return total;
        }
    }

    /**
     * 分组排名：组内按总分降序，同分并列（1,1,3 式单遍扫描）。
     *
     * 【算法讲解】排序后单遍扫描，只记两个变量：
     *   rank —— 当前正在发放的名次；prev —— 前一行的总分。
     *   第 i 行（从 0 数）：若与 prev 不同分 → rank = i+1（名次=序号）；
     *                       若与 prev 同分 → rank 不变（并列，沿用前一名次）。
     * 效果：90,90,80 → 第 0 行 rank=1；第 1 行同分 rank 仍是 1；第 2 行 rank=3。
     * 【为什么不用 SQL 窗口函数】RANK() OVER (ORDER BY score DESC) 一行 SQL 就能做，
     * 但：① 教学上要能单测（Java 内存排序可断言每一步）；② 分组键来自内存关联
     * （studentId→classId 是查 Service 得到的），SQL 侧还要 JOIN 一轮——权衡后放 Java。
     */
    private void rank(Map<Long, List<CalcRow>> groups, boolean byClass) {
        for (List<CalcRow> group : groups.values()) {
            group.sort(Comparator.comparing(CalcRow::getTotal).reversed());
            int rank = 0;
            BigDecimal prev = null;
            for (int i = 0; i < group.size(); i++) {
                CalcRow row = group.get(i);
                if (prev == null || row.getTotal().compareTo(prev) != 0) {
                    rank = i + 1;
                }
                if (byClass) {
                    row.classRank = rank;
                } else {
                    row.collegeRank = rank;
                }
                prev = row.getTotal();
            }
        }
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<AssessScheme> recycleAssessSchemePage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = assessSchemeMapper.countRecycle();
        List<AssessScheme> records = assessSchemeMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreAssessScheme(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (assessSchemeMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

    @Override
    @Transactional
    public void hardDeleteRecycledScheme(Long id) {
        AssessScheme scheme = assessSchemeMapper.findByIdAny(id);
        if (scheme == null || !Integer.valueOf(1).equals(scheme.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "已删除测评方案不存在: id=" + id);
        }
        assessResultMapper.hardDeleteAllBySchemeId(id);
        assessRecordMapper.hardDeleteBySchemeId(id);
        assessSchemeIndicatorMapper.deleteBySchemeId(id);
        assessSchemeMapper.hardDeleteById(id);
    }


    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<AssessIndicator> recycleAssessIndicatorPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = assessIndicatorMapper.countRecycle();
        List<AssessIndicator> records = assessIndicatorMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreAssessIndicator(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (assessIndicatorMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

}
