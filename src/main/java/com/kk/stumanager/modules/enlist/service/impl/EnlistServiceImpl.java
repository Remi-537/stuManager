package com.kk.stumanager.modules.enlist.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.entity.EnlistBranch;
import com.kk.stumanager.modules.enlist.entity.EnlistRecord;
import com.kk.stumanager.modules.enlist.entity.EnlistStatus;
import com.kk.stumanager.modules.enlist.mapper.EnlistRecordMapper;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 征兵入伍业务实现（第 38 课 · 学生申请型模块）。
 *
 * 【本课核心一：学生申请 → 教师审核的完整闭环】
 *   登记（本人，一人一年一条）→ 初审（辅导员本班）→ 终审（书记/院长本院）→ 已入伍；
 *   驳回旁路在 0/1 两级均可（写明原因并站内通知学生），驳回为终态（重新报名 = 新记录）。
 *
 * 【本课核心二：审批人身份与数据范围分离】
 *   角色闸管"能不能审"（confirm=辅导员、audit=书记），范围复核管"能不能审这一条"
 *   （辅导员只能初审本班学生的记录）——与请假模块的三重校验同构。
 *
 * 【本课核心三：状态流转全 CAS】
 *   每一步 UPDATE 带"期望状态"前置条件，影响行数 0 = 并发下已被别人处理（第 36 课口径）。
 */
@Slf4j
@Service
public class EnlistServiceImpl implements EnlistService {

    private final EnlistRecordMapper enlistRecordMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;

    public EnlistServiceImpl(EnlistRecordMapper enlistRecordMapper,
                             StuStudentService stuStudentService,
                             EduClassService eduClassService,
                             SysUserService sysUserService,
                             SysMessageService sysMessageService) {
        this.enlistRecordMapper = enlistRecordMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    // ============================================================
    // 方法 1：apply —— 学生登记（本人；一人一年一条）
    // ============================================================
    @Override
    @Transactional
    public Long apply(EnlistApplyCreate dto) {

        // ── ① 登记人必须是学生：登录账号 → 学生档案（学生身份与角色正交，档案是硬前提）──
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号没有学生档案，无法登记应征");
        }

        // ── ② 一人一年一条在途查重（驳回后可重新登记 = 新记录）────────
        EnlistRecord exist = enlistRecordMapper.findActiveByStudentAndYear(student.getId(), dto.getApplyYear());
        if (exist != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    dto.getApplyYear() + " 年已有应征登记记录（当前状态："
                            + statusText(exist.getStatus()) + "），不可重复登记");
        }

        // ── ③ 组装落库（classId/collegeId 从学生档案冗余同源）─────────
        EnlistRecord record = new EnlistRecord();
        record.setStudentId(student.getId());
        // 第 41 课：不拦未分班学生会写出 class_id=NULL 的行，被列表的 class_id IN / college_id= 条件永久挡在教师视野外（孤儿记录）——入口即拒
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你尚未分班，请先联系辅导员完成分班后再应征");
        }
        record.setClassId(student.getClassId());
        if (student.getClassId() != null) {
            var clazz = eduClassService.findById(student.getClassId());
            record.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        }
        record.setApplyYear(dto.getApplyYear());
        record.setBranch(dto.getBranch());
        record.setContactPhone(dto.getContactPhone());
        record.setRemark(dto.getRemark());
        record.setCreateTime(LocalDateTime.now());
        enlistRecordMapper.insert(record);
        log.info("学生[{}] 登记应征 year={} branch={} id={}", userId, dto.getApplyYear(),
                branchText(dto.getBranch()), record.getId());
        return record.getId();
    }

    // ============================================================
    // 方法 2：myPage —— 我的应征（本人）
    // ============================================================
    @Override
    public PageResult<EnlistRecordVO> myPage(EnlistRecordQuery query) {
        // 本人视角：只按登录账号过滤（SQL 里经 stu_student.user_id 关联），不走管理范围
        query.setUserId(StpUtil.getLoginIdAsLong());
        return doPage(query);
    }

    // ============================================================
    // 方法 3：page —— 管理列表（辅导员本班、书记/院长本院）
    // ============================================================
    @Override
    public PageResult<EnlistRecordVO> page(EnlistRecordQuery query) {

        // ── ① 角色闸：管理列表仅教师角色可见 ───────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "应征管理由辅导员/书记/院长查看");

        // ── ② 数据范围 ────────────────────────────────────────────
        applyScope(query);
        return doPage(query);
    }

    // ============================================================
    // 方法 4：confirm —— 辅导员初审（0 → 1）
    // ============================================================
    @Override
    @Transactional
    public void confirm(Long id, String opinion) {

        // ── ① 角色闸 + 存在性 + 范围 + 状态机 ──────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "初审由辅导员操作");
        EnlistRecord record = findInScope(id, userId);
        assertCanTransit(record, EnlistStatus.CONFIRMED, "只有已登记的记录可以初审");

        // ── ② CAS 初审：WHERE status=0，影响行数 0 = 并发下已被处理 ──
        if (enlistRecordMapper.updateConfirmed(id, userId, opinion) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }
        log.info("用户[{}] 初审应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 5：audit —— 书记/院长终审（1 → 2，通知学生）
    // ============================================================
    @Override
    @Transactional
    public void audit(Long id, String opinion) {

        // ── ① 角色闸 + 存在性 + 范围 + 状态机 ──────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("secretary"), "终审由书记/院长操作");
        EnlistRecord record = findInScope(id, userId);
        assertCanTransit(record, EnlistStatus.AUDITED, "只有初审通过的记录可以终审");

        // ── ② CAS 终审 ────────────────────────────────────────────
        if (enlistRecordMapper.updateAudited(id, userId, opinion) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }

        // ── ③ 站内通知学生（事务内写入：业务回滚则消息不落库）───────
        notifyStudent(record.getStudentId(), "【征兵入伍】终审通过",
                "您的 " + record.getApplyYear() + " 年应征登记已通过终审，请按要求参加后续环节。");
        log.info("用户[{}] 终审应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 6：reject —— 驳回（0/1 → 9，通知学生）
    // ============================================================
    @Override
    @Transactional
    public void reject(Long id, EnlistRejectCreate dto) {

        // ── ① 角色闸（初审级驳回=辅导员、终审级驳回=书记；dean 恒放行）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "驳回由辅导员/书记/院长操作");
        EnlistRecord record = findInScope(id, userId);

        // ── ② 状态闸：0/1 可驳回（期望状态按当前状态传入，一条 CAS 同时校验并写入）──
        EnlistStatus current = EnlistStatus.of(record.getStatus());
        if (!current.canTransitTo(EnlistStatus.REJECTED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + current.getText() + "）不允许驳回");
        }

        if (enlistRecordMapper.updateRejected(id, current.getCode(), userId, dto.getRejectReason()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }

        // ── ③ 站内通知学生（含驳回原因）────────────────────────────
        notifyStudent(record.getStudentId(), "【征兵入伍】登记被驳回",
                "您的 " + record.getApplyYear() + " 年应征登记被驳回，原因：" + dto.getRejectReason());
        log.info("用户[{}] 驳回应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 7：complete —— 标记已入伍（2 → 3，通知学生）
    // ============================================================
    @Override
    @Transactional
    public void complete(Long id) {

        // ── ① 角色闸 + 存在性 + 范围 + 状态机 ──────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("secretary"), "标记入伍由书记/院长操作");
        EnlistRecord record = findInScope(id, userId);
        assertCanTransit(record, EnlistStatus.ENLISTED, "只有终审通过的记录可以标记入伍");

        // ── ② CAS 标记入伍 ─────────────────────────────────────────
        if (enlistRecordMapper.updateEnlisted(id) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }

        // ── ③ 站内通知学生 ─────────────────────────────────────────
        notifyStudent(record.getStudentId(), "【征兵入伍】恭喜入伍",
                "您的 " + record.getApplyYear() + " 年应征已标记入伍，祝军旅生涯顺利！");
        log.info("用户[{}] 标记应征记录[{}]已入伍", userId, id);
    }

    // ============================================================
    // 私有助手
    // ============================================================

    /** 分页公共段：兜底 + 计数 + 文案翻译 */
    private PageResult<EnlistRecordVO> doPage(EnlistRecordQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        long total = enlistRecordMapper.findCountByQuery(query);
        List<EnlistRecordVO> records = enlistRecordMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setBranchText(branchText(vo.getBranch()));
                    vo.setStatusText(statusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    /** 存在性 + 数据范围复核（初审/终审/驳回/入伍统一入口） */
    private EnlistRecord findInScope(Long id, Long userId) {
        EnlistRecord record = enlistRecordMapper.findById(id);
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
        }
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return record;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(record.getCollegeId())) return record;
            // 跨院与"不存在"同口径 404（防探测）；角色不足才是 403（requireAnyRole 层）
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + record.getId());
        }
        if (roles.contains("counselor")) {
            if (record.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(record.getClassId())) return record;
            // 跨班与"不存在"同口径 404
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + record.getId());
        }
        // 其他无权限角色：与"不存在"同口径 404（角色闸在 requireAnyRole，那里才 403）
        throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + record.getId());
    }

    /** 状态机转移校验（统一文案） */
    private void assertCanTransit(EnlistRecord record, EnlistStatus target, String message) {
        EnlistStatus current = EnlistStatus.of(record.getStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    message + "（当前：" + current.getText() + "）");
        }
    }

    /** 站内通知学生（经档案反查登录账号；无档案/无账号则跳过不阻断业务） */
    private void notifyStudent(Long studentId, String title, String content) {
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student != null && student.getUserId() != null) {
            // 发送前按列长截断：sys_message.title VARCHAR(100)、content VARCHAR(500)，
            // 驳回原因可长 500，拼接后超长会在发送时 500 并回滚整个驳回事务
            sysMessageService.sendMessage(student.getUserId(), truncate(title, 100), truncate(content, 500));
        }
    }

    /** 列长截断：超长直接截到列上限（null 原样返回） */
    private String truncate(String text, int maxLen) {
        if (text == null) return null;
        return text.length() > maxLen ? text.substring(0, maxLen) : text;
    }

    /** 读路径数据范围（管理列表）：dean/书记本院、辅导员本班、其他角色恒不匹配 */
    private void applyScope(EnlistRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(eduClassService.findClassIdsOrNone(userId));
            return;
        }
        query.setCollegeId(-1L);
        query.setClassIds(List.of(-1L));
    }

    /** 多角色闸：admin/dean 恒放行；命中任一角色即放行 */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /** 军种文案（未知码兜底） */
    private String branchText(Integer code) {
        return EnlistBranch.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    /** 状态文案（未知码兜底） */
    private String statusText(Integer code) {
        return EnlistStatus.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }
}