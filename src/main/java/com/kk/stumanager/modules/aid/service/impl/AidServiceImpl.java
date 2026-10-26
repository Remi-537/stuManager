package com.kk.stumanager.modules.aid.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.aid.dto.AidAttachmentInput;
import com.kk.stumanager.modules.aid.dto.AidApplicationCreate;
import com.kk.stumanager.modules.aid.dto.AidApplicationQuery;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyCreate;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyQuery;
import com.kk.stumanager.modules.aid.dto.AidFundItemCreate;
import com.kk.stumanager.modules.aid.dto.AidFundItemQuery;
import com.kk.stumanager.modules.aid.dto.AidReviewCreate;
import com.kk.stumanager.modules.aid.entity.AidApplication;
import com.kk.stumanager.modules.aid.entity.AidApplicationStatus;
import com.kk.stumanager.modules.aid.entity.AidDifficultyApply;
import com.kk.stumanager.modules.aid.entity.AidDifficultyStatus;
import com.kk.stumanager.modules.aid.entity.AidFundItem;
import com.kk.stumanager.modules.aid.entity.AidFundStatus;
import com.kk.stumanager.modules.aid.entity.AidReview;
import com.kk.stumanager.modules.aid.mapper.AidApplicationMapper;
import com.kk.stumanager.modules.aid.mapper.AidDifficultyApplyMapper;
import com.kk.stumanager.modules.aid.mapper.AidFundItemMapper;
import com.kk.stumanager.modules.aid.mapper.AidReviewMapper;
import com.kk.stumanager.modules.aid.service.AidService;
import com.kk.stumanager.modules.aid.vo.AidApplicationVO;
import com.kk.stumanager.modules.aid.vo.AidAttachmentVO;
import com.kk.stumanager.modules.aid.vo.AidDifficultyApplyVO;
import com.kk.stumanager.modules.aid.vo.AidFundItemVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysDictData;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysDictDataService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资助工作业务实现（第 16 课）。
 *
 * ★★★ 本文件用法（教学模式定稿，docs/0待 顶部有记录）★★★
 * import/字段/构造器/私有助手 = 骨架，已写好，不用动。
 * 14 个业务方法 = 签名真实 + 方法体内两段式注释：
 *   第一段【步骤说明】：① ② ③ 伪代码——写清楚"调什么方法、判什么条件、抛什么错"；
 *   第二段【参考代码】：每行以「// 」开头的完整 Java 代码，位于对应步骤说明下方。
 *   每个步骤组之间空一行，方便你一步步对照编写。
 * 照抄方式：去掉行首「// 」把参考代码敲进方法体（IDEA 可选中注释块按 Ctrl+/ 反转注释）。
 *
 * 全局套路：① 身份/角色闸 → ② 存在性校验（null 抛 404）
 *   → ③ 业务规则（状态机/窗口期/资格/名额）→ ④ 落库 + 通知（同事务）。
 */
@Slf4j
@Service
public class AidServiceImpl implements AidService {

    // ===== 依赖注入（骨架，不用写）=====
    private final AidFundItemMapper aidFundItemMapper;
    private final AidDifficultyApplyMapper aidDifficultyApplyMapper;
    private final AidApplicationMapper aidApplicationMapper;
    private final AidReviewMapper aidReviewMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysDictDataService sysDictDataService;
    private final SysMessageService sysMessageService;
    private final ObjectMapper objectMapper;

    public AidServiceImpl(AidFundItemMapper aidFundItemMapper,
                          AidDifficultyApplyMapper aidDifficultyApplyMapper,
                          AidApplicationMapper aidApplicationMapper,
                          AidReviewMapper aidReviewMapper,
                          StuStudentService stuStudentService,
                          EduClassService eduClassService,
                          SysUserService sysUserService,
                          SysDictDataService sysDictDataService,
                          SysMessageService sysMessageService,
                          ObjectMapper objectMapper) {
        this.aidFundItemMapper = aidFundItemMapper;
        this.aidDifficultyApplyMapper = aidDifficultyApplyMapper;
        this.aidApplicationMapper = aidApplicationMapper;
        this.aidReviewMapper = aidReviewMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysDictDataService = sysDictDataService;
        this.sysMessageService = sysMessageService;
        this.objectMapper = objectMapper;
    }

    /** 单条申请附件上限（与学生端提示保持一致） */
    private static final int MAX_ATTACHMENTS = 10;
    private static final int MAX_FILE_NAME_LENGTH = 200;
    private static final int MAX_FILE_URL_LENGTH = 500;

    // ============================================================
    // 第 1 个：fundPage —— 项目分页（最简单的，找手感）
    // ============================================================
    @Override
    public PageResult<AidFundItemVO> fundPage(AidFundItemQuery query) {

        // ── ① 分页兜底 ──────────────────────────────────────────
        // pageNum 为 null 或 <1 → 置 1；pageSize 为 null 或 <1 → 置 10；pageSize >100 → 置 100
        // （全项目统一口径：非法值收敛到合理范围，三个 if 各占一行）
        // if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        // if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        // if (query.getPageSize() > 100) query.setPageSize(100);
        // 【第 35 课修正】原写法把"页码兜底"和"每页条数兜底"混在一个条件里：
        //   ① 只传 pageNum 不传 pageSize 时，条件为 false → 下面 (pageNum-1)*pageSize 拆箱 NPE → 500；
        //   ② pageNum=0 时同样进不来 → LIMIT -10, 10 → SQL 报错。
        // 现在按全项目统一口径：页码与每页条数各判各的。
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100){
            query.setPageSize(100);
        }

        // ── ② 只查未删除 ────────────────────────────────────────
        // query.setDeleted(0)
        // query.setDeleted(0);

        query.setDeleted(0);
        // ── ③ 算偏移量 ──────────────────────────────────────────
        // offset = (pageNum-1) * pageSize；(long) 强转防止两个 int 相乘溢出
        // query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        query.setOffset((long)(query.getPageNum() - 1) * (long)query.getPageSize());

        // ── ③.5 学院范围（第 43 课项目院级化）──────────────────────────
        // 资助项目不再全校共享：admin=全量（系统兜底）；院长/书记/辅导员/学生一律只看本院项目。
        // 推不出学院落 -1 恒不匹配（踩坑 #22：空范围绝不等于全范围）。
        Long fundPageUserId = StpUtil.getLoginIdAsLong();
        List<String> fundPageRoles = sysUserService.findRoleCodes(fundPageUserId);
        if (!fundPageRoles.contains("admin")) {
            Long myCollege = resolveUserCollege(fundPageUserId);
            query.setFilterCollegeId(myCollege != null ? myCollege : -1L);
        }

        // ── ③.6 学生只看报名中的项目（第 68 课）───────────────────────
        // 草稿/评审中/已结束的项目对学生没有申请价值；后端强制收敛，防前端伪造 status=0 看到草稿。
        if (fundPageRoles.contains("student") || fundPageRoles.contains("student_admin")) {
            query.setStatus(AidFundStatus.OPEN.getCode());
        }

        // ── ④ 先查总数再查当前页 ────────────────────────────────
        // total = aidFundItemMapper.findCountByQuery(query)
        // list  = aidFundItemMapper.findByQuery(query)
        // long total = aidFundItemMapper.findCountByQuery(query);
        // List<AidFundItem> list = aidFundItemMapper.findByQuery(query);

        long total = aidFundItemMapper.findCountByQuery(query);
        List<AidFundItem> list = aidFundItemMapper.findByQuery(query);

        // ── ⑤ 实体转 VO + 状态文案翻译 ──────────────────────────
        // stream().map(item -> { vo = AidFundItemVO.from(item);
        //   vo.setStatusText(AidFundStatus.of(item.getStatus()).getText()); return vo; }).toList()
        // List<AidFundItemVO> records = list.stream().map(item -> {
        //     AidFundItemVO vo = AidFundItemVO.from(item);
        //     vo.setStatusText(AidFundStatus.of(item.getStatus()).getText());
        //     return vo;
        // }).toList();

        List<AidFundItemVO> records = list.stream().map(item -> {
            AidFundItemVO vo = AidFundItemVO.from(item);
            vo.setStatusText(AidFundStatus.textOf(item.getStatus()));   // M-25：脏码返回"未知"，不整页 500
            return vo;
        }).toList();

        // ── ⑥ 返回分页结果 ──────────────────────────────────────
        // return new PageResult<>(total, records)
        // return new PageResult<>(total, records);
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 第 2 个：createFundItem —— 创建项目（初始=草稿）
    // ============================================================
    @Override
    @Transactional
    public Long createFundItem(AidFundItemCreate dto) {

        // ── ① 角色闸 ────────────────────────────────────────────
        // userId = StpUtil.getLoginIdAsLong()；requireRole(userId, "dean", "仅院长可创建资助项目")
        // （dean 恒兜底放行——见私有助手 requireRole）
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "仅院长可创建资助项目");
        Long userId = StpUtil.getLoginIdAsLong();
        requirePermission("aid:fund:add", "无创建奖助学金项目权限");

        // ── ② 日期先后 ──────────────────────────────────────────
        // dto.getEndDate().isBefore(dto.getStartDate()) → 400"申请截止日期不能早于开始日期"
        // （DTO 只保证非空，保证不了先后——先后是业务规则，放 Service）
        // if (dto.getEndDate().isBefore(dto.getStartDate())) {
        //     throw new BusinessException("申请截止日期不能早于开始日期");
        // }
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException("申请截止日期不能早于开始日期");
        }

        // ── ③ 组装实体 ──────────────────────────────────────────
        // new AidFundItem()，可编辑字段照抄 dto（itemName/fundType/academicYear/quota/
        // amount/difficultyLevel/startDate/endDate/remark）
        // AidFundItem item = new AidFundItem();
        AidFundItem item = new AidFundItem();
        // item.setItemName(dto.getItemName());
        item.setItemName(dto.getItemName());
        // item.setFundType(dto.getFundType());
        item.setFundType(dto.getFundType());
        // item.setAcademicYear(dto.getAcademicYear());
        item.setAcademicYear(dto.getAcademicYear());
        // item.setQuota(dto.getQuota());
        item.setQuota(dto.getQuota());
        // item.setAmount(dto.getAmount());
        item.setAmount(dto.getAmount());
        // item.setDifficultyLevel(dto.getDifficultyLevel());
        item.setDifficultyLevel(dto.getDifficultyLevel());
        // item.setStartDate(dto.getStartDate());
        item.setStartDate(dto.getStartDate());
        // item.setEndDate(dto.getEndDate());
        item.setEndDate(dto.getEndDate());
        // item.setRemark(dto.getRemark());
        item.setRemark(dto.getRemark());

        // ── ③.5 学院归属（第 43 课项目院级化）：归属由服务端定，前端说了不算 ──
        // admin（系统兜底）必须显式指定主办学院；书记/辅导员/院长恒落本院——防"替他院建项目"。
        if (sysUserService.findRoleCodes(userId).contains("admin")) {
            if (dto.getCollegeId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "admin 建资助项目必须指定主办学院");
            }
            item.setCollegeId(dto.getCollegeId());
        } else {
            Long myCollege = resolveUserCollege(userId);
            if (myCollege == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法创建资助项目");
            }
            item.setCollegeId(myCollege);
        }

        // ── ④ 三个固定字段 ──────────────────────────────────────
        // status=AidFundStatus.DRAFT.getCode()（新建=草稿）；deleted=0；createTime=LocalDateTime.now()
        // item.setStatus(AidFundStatus.DRAFT.getCode());
        item.setStatus(AidFundStatus.DRAFT.getCode());
        // item.setDeleted(0);
        item.setDeleted(0);
        // item.setCreateTime(LocalDateTime.now());
        item.setCreateTime(LocalDateTime.now());

        // ── ⑤ 落库并返回 ────────────────────────────────────────
        // aidFundItemMapper.insert(item)（useGeneratedKeys 回填主键）；return item.getId()
        // aidFundItemMapper.insert(item);
        aidFundItemMapper.insert(item);
        // return item.getId();
        return item.getId();
    }

    // ============================================================
    // 第 3 个：updateFundItem —— 编辑（仅草稿可改）
    // ============================================================
    @Override
    @Transactional
    public void updateFundItem(Long id, AidFundItemCreate dto) {

        // ── ① 角色闸 ────────────────────────────────────────────
        // userId = StpUtil.getLoginIdAsLong()；requireRole(userId, "dean", "仅院长可编辑资助项目")
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "仅院长可编辑资助项目");
        Long userId = StpUtil.getLoginIdAsLong();
        requirePermission("aid:fund:update", "无编辑奖助学金项目权限");

        // ── ② 存在性 ────────────────────────────────────────────
        // AidFundItem item = aidFundItemMapper.findById(id)
        // null → 404"资助项目不存在: id=" + id
        // AidFundItem item = aidFundItemMapper.findById(id);
        // if (item == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        // }
        AidFundItem item = aidFundItemMapper.findById(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在：id=" + id);
        }
        requireFundCollege(userId, item);   // 第 43 课：跨院项目闸（防探测口径 404）

        // ── ③ 业务规则一：仅草稿可改 ────────────────────────────
        // item.getStatus() != AidFundStatus.DRAFT.getCode() → 400"只有草稿状态的项目可以编辑"
        // （报名中的项目改了金额/名额会让已申请学生吃亏）
        // if (item.getStatus() != AidFundStatus.DRAFT.getCode()) {
        //     throw new BusinessException("只有草稿状态的项目可以编辑");
        // }
        if (item.getStatus() != AidFundStatus.DRAFT.getCode()) {
            throw new BusinessException("只有草稿状态的项目可以编辑");
        }

        // ── ④ 业务规则二：日期先后 ──────────────────────────────
        // endDate 早于 startDate → 400"申请截止日期不能早于开始日期"
        // if (dto.getEndDate().isBefore(dto.getStartDate())) {
        //     throw new BusinessException("申请截止日期不能早于开始日期");
        // }

        if (dto.getStartDate() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "开始时间或截止时间不可为空");
        }
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException("申请截止日期不能早于开始日期");
        }

        // ── ⑤ 基于查出的实体改造 ────────────────────────────────
        // 只盖可编辑字段（itemName/fundType/academicYear/quota/amount/difficultyLevel/
        // startDate/endDate/remark）——踩坑 #11：避免把 NOT NULL 列写成 null
        // item.setItemName(dto.getItemName());
        item.setItemName(dto.getItemName());
        // item.setFundType(dto.getFundType());
        item.setFundType(dto.getFundType());
        // item.setAcademicYear(dto.getAcademicYear());
        item.setAcademicYear(dto.getAcademicYear());
        // item.setQuota(dto.getQuota());
        item.setQuota(dto.getQuota());
        // item.setAmount(dto.getAmount());
        item.setAmount(dto.getAmount());
        // item.setDifficultyLevel(dto.getDifficultyLevel());
        item.setDifficultyLevel(dto.getDifficultyLevel());
        // item.setStartDate(dto.getStartDate());
        item.setStartDate(dto.getStartDate());
        // item.setEndDate(dto.getEndDate());
        item.setEndDate(dto.getEndDate());
        // item.setRemark(dto.getRemark());
        item.setRemark(dto.getRemark());

        // ── ⑥ 落库 ──────────────────────────────────────────────
        // aidFundItemMapper.update(item)
        // aidFundItemMapper.update(item);
        aidFundItemMapper.update(item);
    }

    // ============================================================
    // 第 4 个：deleteFundItem —— 删除（引用保护）
    // ============================================================
    @Override
    @Transactional
    public void deleteFundItem(Long id) {

        // ── ① 角色闸 ────────────────────────────────────────────
        // requireRole(userId, "dean", "仅院长可删除资助项目")
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "仅院长可删除资助项目");
        Long userId = StpUtil.getLoginIdAsLong();
        requirePermission("aid:fund:delete", "无删除奖助学金项目权限");

        // ── ② 存在性 ────────────────────────────────────────────
        // findById(id) → null 404"资助项目不存在: id=" + id
        // AidFundItem item = aidFundItemMapper.findById(id);
        AidFundItem item = aidFundItemMapper.findById(id);
        // if (item == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        // }
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        }
        requireFundCollege(userId, item);   // 第 43 课：跨院项目闸（防探测口径 404）

        // ── ③ 引用保护 ──────────────────────────────────────────
        // aidApplicationMapper.countByFundItem(id) > 0 → 400"该项目已有学生申请，禁止删除"
        // （防孤儿申请——第 8 课引用保护链同款思想）
        // if (aidApplicationMapper.countByFundItem(id) > 0) {
        //     throw new BusinessException("该项目已有学生申请，禁止删除");
        // }
        if (aidApplicationMapper.countByFundItem(id) > 0){
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该项目已有学生申请，禁止删除");
        }

        // ── ④ 软删 ──────────────────────────────────────────────
        // aidFundItemMapper.softDeleteById(id)（回收站口径）
        // aidFundItemMapper.softDeleteById(id);
        aidFundItemMapper.softDeleteById(id);
    }

    // ============================================================
    // 第 5 个：publishFundItem —— 发布（草稿 → 报名中）
    // ============================================================
    @Override
    @Transactional
    public void publishFundItem(Long id) {

        // ── ① 角色闸 ────────────────────────────────────────────
        // requireRole(userId, "dean", "仅院长可发布资助项目")
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "仅院长可发布资助项目");
        Long userId = StpUtil.getLoginIdAsLong();
        requirePermission("aid:fund:operate", "无发布奖助学金项目权限");

        // ── ② 存在性 ────────────────────────────────────────────
        // findById(id) → null 404"资助项目不存在: id=" + id
        // AidFundItem item = aidFundItemMapper.findById(id);
        AidFundItem item = aidFundItemMapper.findById(id);
        // if (item == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        // }
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        }
        requireFundCollege(userId, item);   // 第 43 课：跨院项目闸（防探测口径 404）

        // ── ③ 状态机：草稿 → 报名中 ─────────────────────────────
        // AidFundStatus current = AidFundStatus.of(item.getStatus())
        // !current.canTransitTo(AidFundStatus.OPEN) → 400"状态流转不合法: ... -> ..."
        // （canTransitTo 是唯一权威，非法流转在代码层被拦）
        // AidFundStatus current = AidFundStatus.of(item.getStatus());
        // if (!current.canTransitTo(AidFundStatus.OPEN)) {
        //     throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + AidFundStatus.OPEN.getText());
        // }
        if (!AidFundStatus.of(item.getStatus()).canTransitTo(AidFundStatus.OPEN)) {
            throw new BusinessException("状态流转不合法: " + AidFundStatus.of(item.getStatus()).getText() + " -> " + AidFundStatus.OPEN.getText());
        }

        // ── ④ 落状态 ────────────────────────────────────────────
        // aidFundItemMapper.updateStatus(id, AidFundStatus.OPEN.getCode())
        // aidFundItemMapper.updateStatus(id, AidFundStatus.OPEN.getCode());
        aidFundItemMapper.updateStatus(id, AidFundStatus.OPEN.getCode());
    }

    // ============================================================
    // 第 6 个：startReview —— 开始评审（须已过截止日）
    // ============================================================
    @Override
    @Transactional
    public void startReview(Long id) {

        // ── ① 角色闸 ────────────────────────────────────────────
        // requireRole(userId, "dean", "仅院长可开始评审")
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "仅院长可开始评审");
        Long userId = StpUtil.getLoginIdAsLong();
        requirePermission("aid:fund:operate", "无开始评审权限");

        // ── ② 存在性 ────────────────────────────────────────────
        // findById(id) → null 404"资助项目不存在: id=" + id
        // AidFundItem item = aidFundItemMapper.findById(id);
        // if (item == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        // }
        AidFundItem item = aidFundItemMapper.findById(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        }
        requireFundCollege(userId, item);   // 第 43 课：跨院项目闸（防探测口径 404）

        // ── ③ 业务规则：时间到才能走 ────────────────────────────
        // LocalDate.now().isBefore(item.getEndDate()) → 400"申请尚未截止，不能开始评审"
        // if (LocalDate.now().isBefore(item.getEndDate())) {
        //     throw new BusinessException("申请尚未截止，不能开始评审");
        // }
        if (LocalDate.now().isBefore(item.getEndDate())) {
            throw new BusinessException("申请尚未截止，不能开始评审");
        }


        // ── ④ 状态机：报名中 → 评审中 ───────────────────────────
        // !canTransitTo(AidFundStatus.REVIEWING) → 400"状态流转不合法: ... -> ..."
        // AidFundStatus current = AidFundStatus.of(item.getStatus());
        // if (!current.canTransitTo(AidFundStatus.REVIEWING)) {
        //     throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + AidFundStatus.REVIEWING.getText());
        // }
        AidFundStatus current =  AidFundStatus.of(item.getStatus());
        if (!current.canTransitTo(AidFundStatus.REVIEWING)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + AidFundStatus.REVIEWING.getText());
        }

        // ── ⑤ 落状态 ────────────────────────────────────────────
        // aidFundItemMapper.updateStatus(id, AidFundStatus.REVIEWING.getCode())
        // aidFundItemMapper.updateStatus(id, AidFundStatus.REVIEWING.getCode());
        aidFundItemMapper.updateStatus(id, AidFundStatus.REVIEWING.getCode());
    }

    // ============================================================
    // 第 7 个：finishFundItem —— 结束（评审中 → 已结束）
    // ============================================================
    @Override
    @Transactional
    public void finishFundItem(Long id) {

        // ── ① 角色闸 ────────────────────────────────────────────
        // requireRole(userId, "dean", "仅院长可结束资助项目")
        // Long userId = StpUtil.getLoginIdAsLong();
        // requireRole(userId, "dean", "仅院长可结束资助项目");
        Long userId = StpUtil.getLoginIdAsLong();
        requirePermission("aid:fund:operate", "无结束奖助学金项目权限");

        // ── ② 存在性 ────────────────────────────────────────────
        // findById(id) → null 404"资助项目不存在: id=" + id
        // AidFundItem item = aidFundItemMapper.findById(id);
        AidFundItem item = aidFundItemMapper.findById(id);
        // if (item == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        // }
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + id);
        }
        requireFundCollege(userId, item);   // 第 43 课：跨院项目闸（防探测口径 404）

        // ── ③ 状态机：评审中 → 已结束 ───────────────────────────
        // !canTransitTo(AidFundStatus.FINISHED) → 400"状态流转不合法: ... -> ..."
        // AidFundStatus current = AidFundStatus.of(item.getStatus());
        AidFundStatus current = AidFundStatus.of(item.getStatus());
        // if (!current.canTransitTo(AidFundStatus.FINISHED)) {
        //     throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + AidFundStatus.FINISHED.getText());
        // }
        if (!current.canTransitTo(AidFundStatus.FINISHED)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + AidFundStatus.FINISHED.getText());
        }

        // ── ④ 落状态 ────────────────────────────────────────────
        // aidFundItemMapper.updateStatus(id, AidFundStatus.FINISHED.getCode())
        // aidFundItemMapper.updateStatus(id, AidFundStatus.FINISHED.getCode());
        aidFundItemMapper.updateStatus(id, AidFundStatus.FINISHED.getCode());
    }

    // ============================================================
    // 第 8 个：applyDifficulty —— 申请困难认定
    // ============================================================
    @Override
    @Transactional
    public Long applyDifficulty(AidDifficultyApplyCreate dto) {

        // ── ① 身份：学生本人申请 / 教师代单个学生申请（第 29 课整改 21）──
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student;
        if (dto.getStudentId() != null) {
            // 教师代申请：辅导员/书记/院长，且目标学生必须在本人的数据范围内
            requirePermission("aid:difficulty:apply", "无代学生申请困难认定权限");
            student = stuStudentService.findByIdAny(dto.getStudentId());
            if (student == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + dto.getStudentId());
            }
            assertStudentInScope(userId, student.getId(), student.getClassId());
        } else {
            // 学生本人申请：档案由登录态推导，不信任前端 id——数据权限铁律
            student = stuStudentService.findByUserId(userId);
            if (student == null) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可申请困难认定");
            }
        }

        // ── ② 重复申请检查 ──────────────────────────────────────
        // 用 AidDifficultyApplyQuery 查自己的申请（userId=student.getId()，pageSize=100），
        // anyMatch 状态是 待评议(0) 或 待学院审核(1) → 400"已有进行中的困难认定申请"
        // AidDifficultyApplyQuery check = new AidDifficultyApplyQuery();
        AidDifficultyApplyQuery check = new AidDifficultyApplyQuery();
        // check.setUserId(student.getId());
        // （第 22 课整改：此处曾误写 userId——Query.userId 在 XML 里映射 a.student_id，
        //   而 userId 是登录账号 id，两者不同 → 重复申请检查查错对象、去重失效）
        check.setUserId(student.getId());
        // check.setPageNum(1);
        check.setPageNum(1);
        // check.setPageSize(100);
        check.setPageSize(100);
        // （第 22 课批次 1 测试暴露的存量 bug：此查询没算偏移量——
        //   XML 的 LIMIT #{offset}, #{pageSize} 在 offset=null 时拼出 LIMIT null → SQL 语法错，
        //   申请认定接口从第一天起就是坏的，因无测试从未暴露。offset=(1-1)*100=0）
        check.setOffset(0L);
        // boolean pending = aidDifficultyApplyMapper.findByQuery(check).stream()
        //         .anyMatch(v -> v.getStatus() == AidDifficultyStatus.PENDING_CLASS.getCode()
        //                 || v.getStatus() == AidDifficultyStatus.PENDING_COLLEGE.getCode());
        // if (pending) {
        //     throw new BusinessException("已有进行中的困难认定申请");
        // }
        boolean pending = aidDifficultyApplyMapper.findByQuery(check).stream()
                .anyMatch(v -> v.getStatus() == AidDifficultyStatus.PENDING_CLASS.getCode()
                || v.getStatus() == AidDifficultyStatus.PENDING_COLLEGE.getCode());
        if (pending) {
            throw new BusinessException("已有进行中的困难认定申请");
        }

        // ── ③ 落库（初始状态=待评议）────────────────────────────
        // new AidDifficultyApply()：studentId=student.getId()、reason=dto.getReason()、
        // status=AidDifficultyStatus.PENDING_CLASS.getCode()、deleted=0、createTime=now
        // AidDifficultyApply apply = new AidDifficultyApply();
        // apply.setStudentId(student.getId());
        // apply.setReason(dto.getReason());
        // apply.setStatus(AidDifficultyStatus.PENDING_CLASS.getCode());
        // apply.setDeleted(0);
        // apply.setCreateTime(LocalDateTime.now());
        // aidDifficultyApplyMapper.insert(apply);
        // return apply.getId();
        AidDifficultyApply apply = new AidDifficultyApply();
        apply.setStudentId(student.getId());
        apply.setReason(dto.getReason());
        apply.setAttachmentJson(attachmentsToJson(dto.getAttachments()));
        apply.setStatus(AidDifficultyStatus.PENDING_CLASS.getCode());
        apply.setDeleted(0);
        apply.setCreateTime(LocalDateTime.now());
        aidDifficultyApplyMapper.insert(apply);
        return apply.getId();
    }

    // ============================================================
    // 第 9 个：applyAid —— 申请资助（本课核心：五道资格校验 + 两个快照）
    // ============================================================
    @Override
    @Transactional
    public Long applyAid(AidApplicationCreate dto) {

        // ── ① 身份 ──────────────────────────────────────────────
        // StuStudent student = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong())
        // student == null → 403"仅学生可申请资助"
        // Long userId = StpUtil.getLoginIdAsLong();
        Long userId = StpUtil.getLoginIdAsLong();
        // StuStudent student = stuStudentService.findByUserId(userId);
        StuStudent student = stuStudentService.findByUserId(userId);
        // if (student == null) {
        //     throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可申请资助");
        // }
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可申请资助");
        }

        // ── ② 项目存在且报名中 ─────────────────────────────────
        // AidFundItem item = aidFundItemMapper.findById(dto.getFundItemId())
        // null → 404"资助项目不存在: id=" + dto.getFundItemId()
        // item.getStatus() != AidFundStatus.OPEN.getCode() → 400"项目不在报名中，无法申请"
        // AidFundItem item = aidFundItemMapper.findById(dto.getFundItemId());
        AidFundItem item = aidFundItemMapper.findById(dto.getFundItemId());
        // if (item == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + dto.getFundItemId());
        // }
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + dto.getFundItemId());
        }
        requireFundCollege(userId, item);   // 第 43 课：跨院项目闸（防探测口径 404）
        // if (item.getStatus() != AidFundStatus.OPEN.getCode()) {
        //     throw new BusinessException("项目不在报名中，无法申请");
        // }
        if (item.getStatus() != AidFundStatus.OPEN.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目不在报名中，无法申请");
        }

        // ── ③ 窗口期 ────────────────────────────────────────────
        // LocalDate today = LocalDate.now()
        // today.isBefore(item.getStartDate()) → 400"项目尚未开始申请"
        // today.isAfter(item.getEndDate()) → 400"项目申请已截止"
        LocalDate today = LocalDate.now();
        if (today.isBefore(item.getStartDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目尚未开始申请");
        }
        if (today.isAfter(item.getEndDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目申请已截止");
        }

        // ── ④ 困难等级资格 ──────────────────────────────────────
        // AidDifficultyApply passed = aidDifficultyApplyMapper.findLatestPassedByStudent(student.getId())
        // String studentLevel = passed == null ? null : passed.getLevel()
        // 若 item.getDifficultyLevel() 非空：studentLevel == null
        // 或 rankOf(studentLevel) < rankOf(item.getDifficultyLevel())
        // → 400"困难等级不满足该项目要求"（rankOf 等级序见私有助手）
        // AidDifficultyApply passed = aidDifficultyApplyMapper.findLatestPassedByStudent(student.getId());
        AidDifficultyApply passed = aidDifficultyApplyMapper.findLatestPassedByStudent(student.getId());
        String studentLevel = passed == null ? null : passed.getLevel();
        if (item.getDifficultyLevel() != null && !item.getDifficultyLevel().isBlank()) {
            if (studentLevel == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "困难等级不满足该项目要求");
            }
            if (rankOf(studentLevel) < rankOf(item.getDifficultyLevel())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "困难等级不满足该项目要求");
            }
        }

        // ── ⑤ 同项目去重 ────────────────────────────────────────
        // aidApplicationMapper.countByStudentAndFundItem(student.getId(), dto.getFundItemId()) > 0
        // → 400"你已申请过该项目，请勿重复申请"
        // if (aidApplicationMapper.countByStudentAndFundItem(student.getId(), dto.getFundItemId()) > 0) {
        //     throw new BusinessException("你已申请过该项目，请勿重复申请");
        // }
        if (aidApplicationMapper.countByStudentAndFundItem(student.getId(), dto.getFundItemId()) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你已申请过该项目，请勿重复申请");
        }

        // ── ⑥ 落库（两个快照）───────────────────────────────────
        // new AidApplication()：studentId、fundItemId=item.getId()、
        // difficultyLevel=studentLevel（快照！）、amount=item.getAmount()（快照！）、
        // reason=dto.getReason()、status=待评议、deleted=0、createTime=now
        // （快照含义：此后项目金额/认定结果变了，本条申请依然自洽）
        AidApplication application = new AidApplication();
        application.setStudentId(student.getId());
        application.setFundItemId(item.getId());
        application.setDifficultyLevel(studentLevel);
        application.setAmount(item.getAmount());
        application.setReason(dto.getReason());
        application.setAttachmentJson(attachmentsToJson(dto.getAttachments()));
        application.setStatus(AidApplicationStatus.PENDING_CLASS.getCode());
        application.setDeleted(0);
        application.setCreateTime(LocalDateTime.now());

        // ── ⑦ 落库并返回 ────────────────────────────────────────
        // aidApplicationMapper.insert(application)；return application.getId()
        // 【H-05】⑤ 的预检是"先查后插"，并发下两个请求会同时通过预检 → 双插。
        //   数据库唯一键（aid_application(student_id, fund_item_id)）是最终防线：
        //   撞键抛 DuplicateKeyException，转成与预检同义的 400（而不是落成 500）。
        try {
            aidApplicationMapper.insert(application);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你已申请过该项目，请勿重复提交");
        }
        return application.getId();
    }

    // ============================================================
    // 第 10 个：difficultyPage —— 认定分页（数据权限 + 文案翻译）
    // ============================================================
    @Override
    public PageResult<AidDifficultyApplyVO> difficultyPage(AidDifficultyApplyQuery query) {

        // ── ① 数据权限 ──────────────────────────────────────────
        // applyScope(query)：dean/书记本院 / 辅导员本班 / 学生本人（私有助手已写好）
        // （第 22 课整改：此前该行被注释——认定分页曾对所有人全量放行，横向越权洞）
        applyScope(query);

        // ── ② 空范围守卫 ────────────────────────────────────────
        // classIds 非 null 且空（辅导员没带班）→ 直接返回空页
        // （空范围 ≠ 全范围，踩坑 #22）
        // if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
        //     return new PageResult<>(0, List.of());
        // }
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }

        // ── ③ 分页兜底 + 偏移量 ─────────────────────────────────
        // 同 fundPage 的三个 if + setOffset
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        // ── ④ 总数 + 当前页 ─────────────────────────────────────
        // total = findCountByQuery；records = findByQuery（XML 三表 JOIN 带出姓名/班级）
        long total = aidDifficultyApplyMapper.findCountByQuery(query);
        List<AidDifficultyApplyVO> records = aidDifficultyApplyMapper.findByQuery(query);

        // ── ⑤ 文案翻译 ──────────────────────────────────────────
        // statusText 用 AidDifficultyStatus.of(...).getText()；level 非空时
        // levelText 用 dictText("difficulty_level", vo.getLevel())
        // 第 36 课：字典一次查全建 Map，循环内查 Map（原来逐行 dictText = 每行一次库往返）
        Map<String, String> levelLabels = dictLabels("difficulty_level");
        records.forEach(vo -> {
            vo.setStatusText(AidDifficultyStatus.textOf(vo.getStatus()));   // M-25：脏码返回"未知"
            if (vo.getLevel() != null) {
                vo.setLevelText(levelLabels.getOrDefault(vo.getLevel(), vo.getLevel()));
            }
        });
        fillDifficultyAttachments(records);

        // ── ⑥ 返回 ─────────────────────────────────────────────
        // return new PageResult<>(total, records)
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 第 11 个：aidPage —— 申请分页（与第 10 个同套路）
    // ============================================================
    @Override
    public PageResult<AidApplicationVO> aidPage(AidApplicationQuery query) {

        // ── ① 数据权限 ──────────────────────────────────────────
        // applyScope(query)
        // applyScope(query);
        applyScope(query);

        // ── ② 空范围守卫 ────────────────────────────────────────
        // classIds 非 null 且空 → 返回空页
        // if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
        //     return new PageResult<>(0, List.of());
        // }
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }

        // ── ③ 分页兜底 + 偏移量 ─────────────────────────────────
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        // ── ④ 总数 + 当前页 ─────────────────────────────────────
        long total = aidApplicationMapper.findCountByQuery(query);
        List<AidApplicationVO> records = aidApplicationMapper.findByQuery(query);

        // ── ⑤ 文案翻译 ──────────────────────────────────────────
        // statusText 用 AidApplicationStatus；difficultyLevel 非空时
        // difficultyLevelText 用 dictText("difficulty_level", ...)
        // records.forEach(vo -> {
        //     vo.setStatusText(AidApplicationStatus.of(vo.getStatus()).getText());
        //     if (vo.getDifficultyLevel() != null) {
        //         vo.setDifficultyLevelText(dictText("difficulty_level", vo.getDifficultyLevel()));
        //     }
        // });
        // 第 36 课：同上，字典一次查全建 Map（查不到兜底返回原编码）
        Map<String, String> diffLevelLabels = dictLabels("difficulty_level");
        records.forEach(vo -> {
            vo.setStatusText(AidApplicationStatus.textOf(vo.getStatus()));   // M-25：脏码返回"未知"
            if (vo.getDifficultyLevel() != null) {
                vo.setDifficultyLevelText(diffLevelLabels.getOrDefault(vo.getDifficultyLevel(), vo.getDifficultyLevel()));
            }
        });
        fillApplicationAttachments(records);

        // ── ⑥ 返回 ─────────────────────────────────────────────
        // return new PageResult<>(total, records);
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 第 1待 个：review —— 评审入口（级别匹配 → 落记录 → 分流）
    // ============================================================
    @Override
    @Transactional
    public void review(AidReviewCreate dto) {

        // ── ① 登录人 + 结论布尔 ─────────────────────────────────
        // Long userId = StpUtil.getLoginIdAsLong()
        // boolean pass = Integer.valueOf(1).equals(dto.getResult())（1=通过 0=不通过）
        // Long userId = StpUtil.getLoginIdAsLong();
        // boolean pass = Integer.valueOf(1).equals(dto.getResult());
        Long userId = StpUtil.getLoginIdAsLong();
        boolean pass = Integer.valueOf(1).equals(dto.getResult());

        // ── ② 级别匹配 ──────────────────────────────────────────
        // 困难认定保留两级：1→辅导员、2→书记、3→院长；
        // 奖助学金申请改为**单级审核**：只要拥有 aid:review:add 权限 + 数据范围即可，不再绑定角色/级别。
        String bizType = dto.getBizType();
        Integer reviewLevel = dto.getReviewLevel();
        if ("difficulty".equals(bizType)) {
            if (reviewLevel == null || reviewLevel < 1 || reviewLevel > 3) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "评审级别不合法: " + reviewLevel);
            }
            if (reviewLevel == 1) {
                requireRole(userId, "counselor", "一级评审由辅导员执行");
            } else if (reviewLevel == 2) {
                requireRole(userId, "secretary", "二级评审由书记执行");
            } else {
                requireRole(userId, "dean", "三级评审由院长执行");
            }
        } else if ("aid".equals(bizType)) {
            reviewLevel = 1; // 单级审核，留痕统一记 1 级
        } else {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "未知的评审业务类型: " + bizType);
        }


        // ── ③ 落评审记录（只增不改——留痕铁律）──────────────────
        // new AidReview()：bizType/bizId/reviewLevel/reviewerId=userId/
        // result=dto.getResult()/opinion/reviewTime=now → aidReviewMapper.insert(record)
        // AidReview record = new AidReview();
        AidReview record = new AidReview();
        record.setBizType(dto.getBizType());
        record.setBizId(dto.getBizId());
        record.setReviewLevel(reviewLevel);
        record.setReviewerId(userId);
        record.setResult(dto.getResult());
        record.setOpinion(dto.getOpinion());
        record.setReviewTime(LocalDateTime.now());
        aidReviewMapper.insert(record);

        // ── ④ 按业务类型分流 ────────────────────────────────────
        // "difficulty".equals(bizType) → reviewDifficulty(dto, userId, pass)
        // "aid".equals(bizType) → reviewAid(dto, userId, pass)
        // 其他 → 400"未知的评审业务类型: " + dto.getBizType()
        // if ("difficulty".equals(dto.getBizType())) {
        //     reviewDifficulty(dto, userId, pass);
        // } else if ("aid".equals(dto.getBizType())) {
        //     reviewAid(dto, userId, pass);
        // } else {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "未知的评审业务类型: " + dto.getBizType());
        // }
        if ("difficulty".equals(dto.getBizType())) {
            reviewDifficulty(dto, userId, pass);
        } else if ("aid".equals(dto.getBizType())) {
            reviewAid(dto, userId, pass);
        } else {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "未知的评审业务类型: " + dto.getBizType());
        }
    }

    // ============================================================
    // 第 13 个（私有）：reviewDifficulty —— 困难认定评审推进
    // ============================================================
    /** 班级通过→待学院，学院通过→已认定（回填等级）；任一级不通过→未通过 */
    private void reviewDifficulty(AidReviewCreate dto, Long userId, boolean pass) {

        // ── ① 存在性 ────────────────────────────────────────────
        // AidDifficultyApply apply = aidDifficultyApplyMapper.findByIdAny(dto.getBizId())
        // null → 404"困难认定申请不存在: id=" + dto.getBizId()
        // AidDifficultyApply apply = aidDifficultyApplyMapper.findByIdAny(dto.getBizId());
        // if (apply == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "困难认定申请不存在: id=" + dto.getBizId());
        // }
        AidDifficultyApply apply = aidDifficultyApplyMapper.findByIdAny(dto.getBizId());
        if (apply == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "困难认定申请不存在: id=" + dto.getBizId());
        }

        // ── ② 数据权限（写路径复核）────────────────────────────
        // StuStudent student = stuStudentService.findByIdAny(apply.getStudentId())
        // null → 404"学生档案不存在: id=" + apply.getStudentId()
        // assertStudentInScope(userId, student.getId(), student.getClassId())
        // StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        // if (student == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + apply.getStudentId());
        // }
        // assertStudentInScope(userId, student.getId(), student.getClassId());
        StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + apply.getStudentId());
        }
        assertStudentInScope(userId, student.getId(), student.getClassId());

        // ── ③ 计算下一状态 ──────────────────────────────────────
        // !pass → REJECTED
        // pass 且 current==PENDING_CLASS → PENDING_FIRST
        // pass 且 current==PENDING_FIRST → PASSED
        // 其他 → 400"当前状态不允许评审: " + current.getText()
        // AidDifficultyStatus current = AidDifficultyStatus.of(apply.getStatus());
        // AidDifficultyStatus next;
        // if (!pass) {
        //     next = AidDifficultyStatus.REJECTED;
        // } else if (current == AidDifficultyStatus.PENDING_CLASS) {
        //     next = AidDifficultyStatus.PENDING_COLLEGE;
        // } else if (current == AidDifficultyStatus.PENDING_COLLEGE) {
        //     next = AidDifficultyStatus.PASSED;
        // } else {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不允许评审: " + current.getText());
        // }
        AidDifficultyStatus current = AidDifficultyStatus.of(apply.getStatus());
        AidDifficultyStatus next;
        if (!pass) {
            next = AidDifficultyStatus.REJECTED;
        } else if (current == AidDifficultyStatus.PENDING_CLASS) {
            next = AidDifficultyStatus.PENDING_COLLEGE;
        } else if (current == AidDifficultyStatus.PENDING_COLLEGE) {
            next = AidDifficultyStatus.PASSED;
        } else {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不允许评审: " + current.getText());
        }

        // ── ③.5 级别必须与当前阶段绑定（第 36 课修正：防越级审批）────────
        // 【为什么角色闸不够】上面的角色闸只校验"你有没有这一级的权限"，
        //   不校验"当前该不该由这一级审"——辅导员传 reviewLevel=1 就能把"待学院审核"直接推成"已认定"。
        int expectedLevel = difficultyExpectedLevel(current);
        if (dto.getReviewLevel() != expectedLevel) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "评审级别与当前阶段不符：" + current.getText() + " 应由第 " + expectedLevel + " 级评审");
        }

        // ── ④ 状态机校验 ────────────────────────────────────────
        // !current.canTransitTo(next) → 400"状态流转不合法: ... -> ..."
        // if (!current.canTransitTo(next)) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "状态流转不合法: " + current.getText() + " -> " + next.getText());
        // }
        if (!current.canTransitTo(next)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "状态流转不合法: " + current.getText() + " -> " + next.getText());
        }

        // ── ⑤ 认定通过必须指定等级 ──────────────────────────────
        // next==PASSED 且 (dto.getLevel()==null 或 isBlank)
        // → 400"认定通过必须指定困难等级"
        // if (next == AidDifficultyStatus.PASSED && (dto.getLevel() == null || dto.getLevel().isBlank())) {
        //     throw new BusinessException(ErrorCode.BAD_REQUEST, "认定通过必须指定困难等级");
        // }
        if (next == AidDifficultyStatus.PASSED && (dto.getLevel() == null || dto.getLevel().isBlank())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "认定通过必须指定困难等级");
        }

        // ── ⑥ 回填结果 + 通知学生 ───────────────────────────────
        // updateResult(bizId, next==PASSED ? dto.getLevel() : apply.getLevel(), next.getCode(), dto.getOpinion())
        // （等级+状态+意见一次 UPDATE 原子完成）
        // notifyStudent(student.getUserId(), "困难认定评审结果",
        //     "你的困难认定申请" + (pass ? "已通过（等级：" + dto.getLevel() + "）" : "未通过"))
        // 【第 36 课】updateResult 现在带 fromStatus 前置条件（CAS）：
        //   影响行数 0 = 另一个评审已经处理过这条申请 → 必须报错，不能继续发通知（否则学生收到两条矛盾结论）
        int rows = aidDifficultyApplyMapper.updateResult(dto.getBizId(),
                next == AidDifficultyStatus.PASSED ? dto.getLevel() : apply.getLevel(),
                next.getCode(), dto.getOpinion(), current.getCode());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理，请刷新后重试");
        }
        notifyStudent(student.getUserId(), "困难认定评审结果",
                "你的困难认定申请" + (pass ? "已通过（等级：" + dto.getLevel() + "）" : "未通过"));

    }   

    // ============================================================
    // 第 14 个（私有）：reviewAid —— 资助申请评审推进（含名额校验）
    // ============================================================
    /** 三级逐级推进；走到"已通过"前做名额校验（本课核心规则） */
    private void reviewAid(AidReviewCreate dto, Long userId, boolean pass) {

        // ── ① 存在性 ────────────────────────────────────────────
        // AidApplication application = aidApplicationMapper.findByIdAny(dto.getBizId())
        // null → 404"资助申请不存在: id=" + dto.getBizId()
        // AidApplication application = aidApplicationMapper.findByIdAny(dto.getBizId());
        // if (application == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "资助申请不存在: id=" + dto.getBizId());
        // }
        AidApplication application = aidApplicationMapper.findByIdAny(dto.getBizId());
        if (application == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助申请不存在: id=" + dto.getBizId());
        }

        // ── ② 数据权限 ──────────────────────────────────────────
        // StuStudent student = stuStudentService.findByIdAny(application.getStudentId())
        // null → 404"学生档案不存在: id=" + application.getStudentId()
        // assertStudentInScope(userId, student.getId(), student.getClassId())
        // StuStudent student = stuStudentService.findByIdAny(application.getStudentId());
        // if (student == null) {
        //     throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + application.getStudentId());
        // }
        // assertStudentInScope(userId, student.getId(), student.getClassId());
        StuStudent student = stuStudentService.findByIdAny(application.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + application.getStudentId());
        }
        assertStudentInScope(userId, student.getId(), student.getClassId());

        // ── ②.5 项目状态闸（第 68 课：报名中即可审核，无需等截止）─────
        // 旧规则要求项目必须"评审中"才能审批，导致老师必须等报名截止并手动点「开始审核」；
        // 现在允许在"报名中"直接审核：老师可随时处理已提交的申请，名额校验仍在审批时实时执行。
        AidFundItem item = aidFundItemMapper.findById(application.getFundItemId());
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + application.getFundItemId());
        }
        if (item.getStatus() == null
                || (item.getStatus() != AidFundStatus.OPEN.getCode()
                && item.getStatus() != AidFundStatus.REVIEWING.getCode())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目当前状态不允许审核");
        }

        // ── ③ 计算下一状态（第 68 课：单级审核，直接到终态）───────
        AidApplicationStatus current = AidApplicationStatus.of(application.getStatus());
        if (current == AidApplicationStatus.APPROVED || current == AidApplicationStatus.REJECTED) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不允许评审: " + current.getText());
        }
        AidApplicationStatus next = pass
                ? AidApplicationStatus.APPROVED : AidApplicationStatus.REJECTED;


        // ── ④ 状态机校验 ────────────────────────────────────────
        if (!current.canTransitTo(next)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "状态流转不合法: " + current.getText() + " -> " + next.getText());
        }


        // ── ⑤ ★名额校验（只有"学院复审通过"才占名额）────────────
        // next == APPROVED 时：
        // AidFundItem item = aidFundItemMapper.findByIdAny(application.getFundItemId())
        // item != null 且 item.getQuota() > 0 时：
        // long approved = aidApplicationMapper.countApprovedByFundItem(item.getId())
        // approved >= item.getQuota() → 400"该项目名额已满"（不超发）
        // if (next == AidApplicationStatus.APPROVED) {
        //     AidFundItem item = aidFundItemMapper.findByIdAny(application.getFundItemId());
        //     if (item != null && item.getQuota() > 0) {
        //         long approved = aidApplicationMapper.countApprovedByFundItem(item.getId());
        //         if (approved >= item.getQuota()) {
        //             throw new BusinessException("该项目名额已满");
        //         }
        //     }
        // }
        if (next == AidApplicationStatus.APPROVED) {
            // 【第 36 课修正】先锁项目行再数名额：原来是"读-比较-写"，
            //   两个并发审定会各自读到 approved < quota 而双双通过 → 超发（注释里承诺的"不超发"落空）。
            //   SELECT ... FOR UPDATE 让同一项目的审定串行化：后到者在前者提交后重新计数，看到已满即拒。
            item = aidFundItemMapper.findByIdForUpdate(application.getFundItemId());
            // 【H-06 修正】原来只有 item != null 才校验名额，null 直接放行（fail-open）——
            // 项目被并发软删/删除时名额校验形同虚设。null 一律按"不存在"拒绝。
            if (item == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + application.getFundItemId());
            }
            if (item.getQuota() > 0) {
                long approved = aidApplicationMapper.countApprovedByFundItem(item.getId());
                if (approved >= item.getQuota()) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "该项目名额已满");
                }
            }
        }



        // ── ⑥ 落状态 + 通知学生 ─────────────────────────────────
        // aidApplicationMapper.updateStatus(dto.getBizId(), next.getCode())
        // notifyStudent(student.getUserId(), "资助申请评审结果",
        //     "你的资助申请（" + application.getReason() + "）" + (pass ? "已通过当前级评审" : "未通过"))
        // aidApplicationMapper.updateStatus(dto.getBizId(), next.getCode());
        // notifyStudent(student.getUserId(), "资助申请评审结果",
        //         "你的资助申请（" + application.getReason() + "）" + (pass ? "已通过当前级评审" : "未通过"));
        // 状态 CAS（第 36 课）：影响行数 0 = 已被并发处理
        int rows = aidApplicationMapper.updateStatusIf(dto.getBizId(), current.getCode(), next.getCode());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理，请刷新后重试");
        }
        notifyStudent(student.getUserId(), "奖助学金申请审核结果",
                "你的奖助学金申请（" + application.getReason() + "）" + (pass ? "已通过" : "未通过"));
    }

    /**
     * 困难认定：当前状态应由第几级评审（0待评议→1 班级；1待学院审核→2 学院）。
     *
     * @throws BusinessException 状态已是终态（已认定/未通过），不允许再评审
     */
    private int difficultyExpectedLevel(AidDifficultyStatus current) {
        if (current == AidDifficultyStatus.PENDING_CLASS) {
            return 1;
        }
        if (current == AidDifficultyStatus.PENDING_COLLEGE) {
            return 2;
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不允许评审: " + current.getText());
    }

    // ============================================================
    // 方法 10：findApprovedDifficultyLevel —— 跨模块资格校验入口（第 25 课为 award 开放）
    // ============================================================
    @Override
    public String findApprovedDifficultyLevel(Long studentId) {

        // ── 复用已有查询：最近一次"已认定"记录 ────────────────────
        // 【知识点】这个方法不是新写的 SQL，而是把 aid 内部已有的查询能力"开个口子"——
        // 跨模块复用的第一步永远是"先看自己模块有没有现成的能力"，而不是另写一份。
        // 返回 null 与返回 "" 的区别：null = 从未认定；空串 = 认定过但等级没填（脏数据）。
        // 调用方按 null 判断即可，脏数据交给数据治理。
        AidDifficultyApply apply = aidDifficultyApplyMapper.findLatestPassedByStudent(studentId);
        return apply == null ? null : apply.getLevel();
    }

    // ============================================================
    // 私有助手（骨架已写好，读懂即可，不用写）
    // ============================================================

    /** 分页后一次补齐奖助学金申请附件（按 ID 批量查，避免逐行 N+1） */
    private void fillApplicationAttachments(List<AidApplicationVO> records) {
        if (records == null || records.isEmpty()) return;
        List<Long> ids = records.stream().map(AidApplicationVO::getId).toList();
        Map<Long, String> jsonById = new HashMap<>();
        for (AidApplication row : aidApplicationMapper.findAttachmentsByIds(ids)) {
            jsonById.put(row.getId(), row.getAttachmentJson());
        }
        records.forEach(vo -> vo.setAttachments(parseAttachments(jsonById.get(vo.getId()))));
    }

    /** 分页后一次补齐困难认定附件 */
    private void fillDifficultyAttachments(List<AidDifficultyApplyVO> records) {
        if (records == null || records.isEmpty()) return;
        List<Long> ids = records.stream().map(AidDifficultyApplyVO::getId).toList();
        Map<Long, String> jsonById = new HashMap<>();
        for (AidDifficultyApply row : aidDifficultyApplyMapper.findAttachmentsByIds(ids)) {
            jsonById.put(row.getId(), row.getAttachmentJson());
        }
        records.forEach(vo -> vo.setAttachments(parseAttachments(jsonById.get(vo.getId()))));
    }

    /**
     * 附件入参 → 入库 JSON。
     * 只接受上传接口产出的地址（本地 /file/view/ 或 http(s)），挡掉 javascript:/data:；
     * 同名文件重复提交按 URL 去重；无附件返回 null。
     */
    private String attachmentsToJson(List<AidAttachmentInput> inputs) {
        if (inputs == null || inputs.isEmpty()) return null;
        if (inputs.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "附件最多 " + MAX_ATTACHMENTS + " 个");
        }
        List<AidAttachmentVO> items = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        for (AidAttachmentInput input : inputs) {
            if (input == null) continue;
            String url = input.getUrl() == null ? "" : input.getUrl().trim();
            if (!isAllowedFileUrl(url)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "附件地址不合法，请重新上传");
            }
            if (!seenUrls.add(url)) continue;
            AidAttachmentVO item = new AidAttachmentVO();
            item.setName(sanitizeFileName(input.getName(), url));
            item.setUrl(url);
            item.setSize(input.getSize() == null || input.getSize() < 0 ? 0L : input.getSize());
            items.add(item);
        }
        if (items.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception e) {
            log.warn("奖助学金附件序列化失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "附件信息保存失败，请重试");
        }
    }

    /** 入库 JSON → VO；脏数据不让整页 500，降级为空列表 */
    private List<AidAttachmentVO> parseAttachments(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return Arrays.asList(objectMapper.readValue(json, AidAttachmentVO[].class));
        } catch (Exception e) {
            log.warn("奖助学金附件解析失败: {}", e.getMessage());
            return List.of();
        }
    }

    /** 只接受上传接口产出的地址：本地 /file/view/... 或 http(s) 绝对地址 */
    private boolean isAllowedFileUrl(String url) {
        if (url.isEmpty() || url.length() > MAX_FILE_URL_LENGTH
                || url.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        if (url.startsWith("https://") || url.startsWith("http://")) {
            return true;
        }
        return url.startsWith("/") && url.contains("/file/view/") && !url.contains("..");
    }

    /** 文件名只用于展示与下载名：去掉目录部分、控制字符与 Windows 非法字符 */
    private String sanitizeFileName(String raw, String url) {
        String name = raw == null ? "" : raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1)
                .replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", "")
                .trim();
        if (name.isEmpty()) {
            name = url.substring(url.lastIndexOf('/') + 1);
        }
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(name.length() - MAX_FILE_NAME_LENGTH) : name;
    }

    /** 角色闸：dean 恒放行（admin 只做系统管理，不参与业务） */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean") && !roles.contains(roleCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /** 权限闸：Controller 注解是第一道，Service 再复核一次，支持后续自定义角色授权。 */
    private void requirePermission(String perm, String message) {
        if (!StpUtil.hasPermission(perm)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /** 多角色闸：admin/dean 恒放行；命中任一角色即放行（第 29 课：书记/辅导员参与资助管理） */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /**
     * 写路径数据范围复核：dean/书记本院 / 辅导员本班 / 自定义审核老师本院
     * （dean 功能上兜底放行，数据同样以本院为界）。
     * 【H-15】跨院/非本人一律与"学生档案不存在"逐字一致地报 404（防存在性探测），不再返回 403；
     * 学生档案 ID 一并传入，保证探测者无法从文案区分"不存在"与"越权"。
     */
    private void assertStudentInScope(Long userId, Long studentId, Long classId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && classId != null) {
                EduClassVO clazz = eduClassService.findById(classId);
                if (me.getCollegeId().equals(clazz.getCollegeId())) return;
            }
        }
        if (roles.contains("counselor")) {
            if (classId != null && eduClassService.findClassIdsByCounselorId(userId).contains(classId)) return;
        }
        // 自定义审核老师（第 68 课）：拥有 aid:review:add 权限即可审本院学生，不再绑定具体角色
        if (isAidReviewer() && classId != null) {
            Long myCollege = resolveUserCollege(userId);
            EduClassVO clazz = eduClassService.findById(classId);
            if (myCollege != null && myCollege.equals(clazz.getCollegeId())) return;
        }
        throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + studentId);
    }

    /** 读路径数据范围（认定查询）：dean/书记本院 / 辅导员本班 / 自定义审核老师本院 / 学生本人 */
    private void applyScope(AidDifficultyApplyQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            // 未配置归属学院 → -1（空范围恒不匹配，绝不放行为"全部"——踩坑 #22）
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(classScopeOrNone(userId));
            return;
        }
        // 自定义审核老师（第 68 课）：aid:review:add 权限 + 本院范围，否则看不到待审列表
        if (isAidReviewer()) {
            Long myCollege = resolveUserCollege(userId);
            query.setCollegeId(myCollege != null ? myCollege : -1L);
            return;
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    /** 读路径数据范围（申请查询）——与认定同规则 */
    private void applyScope(AidApplicationQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            // 未配置归属学院 → -1（空范围恒不匹配，绝不放行为"全部"——踩坑 #22）
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(classScopeOrNone(userId));
            return;
        }
        // 自定义审核老师（第 68 课）：aid:review:add 权限 + 本院范围
        if (isAidReviewer()) {
            Long myCollege = resolveUserCollege(userId);
            query.setCollegeId(myCollege != null ? myCollege : -1L);
            return;
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    /** 是否为自定义奖助学金审核老师（第 68 课）：拥有 aid:review:add 权限即可，不绑定角色 */
    private boolean isAidReviewer() {
        return StpUtil.hasPermission("aid:review:add");
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * 【踩坑 #22 的"空范围 = 全范围"】XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤，
     * 辅导员就会看到跨院数据——空范围必须显式变成"不可能匹配的值"。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 第 36 课：实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }

    /** 困难等级序：特别困难(3) > 比较困难(2) > 一般困难(1)；未知按 0（最弱） */
    private int rankOf(String level) {
        if (level == null) return 0;
        return switch (level) {
            case "special" -> 3;
            case "comparative" -> 2;
            case "general" -> 1;
            default -> 0;
        };
    }

    /**
     * 字典编码 → (值 → 文案) 映射（跨模块走 SysDictDataService）。
     *
     * 第 36 课：原来是 dictText(code, value) 在 forEach 里逐行调用——**每行都查一次库并拉回整张字典**，
     * 一页 100 行就是 100 次往返（全项目唯一一处真 N+1）。改成"循环前取一次 Map，循环内查 Map"。
     */
    private Map<String, String> dictLabels(String dictCode) {
        return sysDictDataService.findByDictCode(dictCode).stream()
                .collect(Collectors.toMap(SysDictData::getDictValue, SysDictData::getDictLabel, (a, b) -> a));
    }

    /**
     * 登录人的归属学院（第 43 课）：教师取 sys_user.college_id；
     * 学生/学生管理员走 stu_student → edu_class 链路；都推不出返回 null（调用方按 -1 空范围处理）。
     */
    private Long resolveUserCollege(Long userId) {
        SysUser user = sysUserService.findById(userId);
        if (user.getCollegeId() != null) {
            return user.getCollegeId();
        }
        StuStudent stu = stuStudentService.findByUserId(userId);
        if (stu != null && stu.getClassId() != null) {
            return eduClassService.findById(stu.getClassId()).getCollegeId();
        }
        return null;
    }

    /** 资助项目学院归属复核（第 43 课项目院级化）：admin 放行；其余只能动/报本院项目，跨院按"不存在"口径 404 防探测 */
    private void requireFundCollege(Long userId, AidFundItem item) {
        if (sysUserService.findRoleCodes(userId).contains("admin")) {
            return;
        }
        Long myCollege = resolveUserCollege(userId);
        if (myCollege == null || !myCollege.equals(item.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资助项目不存在: id=" + item.getId());
        }
    }

    /** 站内通知学生（与业务同事务） */
    private void notifyStudent(Long studentUserId, String title, String content) {
        sysMessageService.sendMessage(studentUserId, title, content);
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<AidFundItem> recycleAidFundItemPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = aidFundItemMapper.countRecycle();
        List<AidFundItem> records = aidFundItemMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreAidFundItem(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (aidFundItemMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

}