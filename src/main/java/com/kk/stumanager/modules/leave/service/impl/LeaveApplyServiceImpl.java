package com.kk.stumanager.modules.leave.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.leave.dto.LeaveApproveCreate;
import com.kk.stumanager.modules.leave.dto.LeaveApplyCreate;
import com.kk.stumanager.modules.leave.dto.LeaveApplyQuery;
import com.kk.stumanager.modules.leave.entity.LeaveApply;
import com.kk.stumanager.modules.leave.entity.LeaveApprove;
import com.kk.stumanager.modules.leave.entity.LeaveStatus;
import com.kk.stumanager.modules.leave.mapper.LeaveApproveMapper;
import com.kk.stumanager.modules.leave.mapper.LeaveApplyMapper;
import com.kk.stumanager.modules.leave.service.LeaveApplyService;
import com.kk.stumanager.modules.leave.vo.LeaveApplyVO;
import com.kk.stumanager.modules.leave.vo.LeaveApproveVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysConfig;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysConfigService;
import com.kk.stumanager.modules.system.service.SysDictDataService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 请假申请业务实现（第 11 课：状态机第一步）。
 *
 * 本课新知识点：
 * ① 跨模块只走 Service 接口：leave 模块需要学生档案，调 StuStudentService（接口），
 *    不直接碰 StuStudentMapper——模块边界规则（架构文档 5.2）；
 * ② 校验分层：DTO 校验"格式对不对"（非空/长度），Service 校验"合不合理"
 *    （时间先后、类型在不在字典里）——第 3 课知识点在本课落地；
 * ③ java.time + BigDecimal：Duration 算分钟差；0.5 步进向上取整（精确小数不用 double）；
 * ④ 数据权限：身份从 StpUtil 拿，绝不信任前端参数——"谁在操作"由登录态决定。
 */
@Slf4j
@Service
public class LeaveApplyServiceImpl implements LeaveApplyService {

    private final LeaveApplyMapper leaveApplyMapper;
    private final LeaveApproveMapper leaveApproveMapper; // 审批留痕（第 12 课）
    private final StuStudentService stuStudentService;   // 跨模块只走接口（模块边界规则）
    private final SysDictDataService sysDictDataService; // 请假类型必须来自字典（系统唯一权威）
    private final SysConfigService sysConfigService;     // 二级审批阈值 leave.maxDays（第 12 课）
    private final SysUserService sysUserService;         // 角色/用户信息（审批级别与数据范围）
    private final EduClassService eduClassService;       // 辅导员"本班"范围（第 12 课）
    private final SysMessageService sysMessageService;   // 审批结果站内通知（第 12 课）

    public LeaveApplyServiceImpl(LeaveApplyMapper leaveApplyMapper,
                                 LeaveApproveMapper leaveApproveMapper,
                                 StuStudentService stuStudentService,
                                 SysDictDataService sysDictDataService,
                                 SysConfigService sysConfigService,
                                 SysUserService sysUserService,
                                 EduClassService eduClassService,
                                 SysMessageService sysMessageService) {
        this.leaveApplyMapper = leaveApplyMapper;
        this.leaveApproveMapper = leaveApproveMapper;
        this.stuStudentService = stuStudentService;
        this.sysDictDataService = sysDictDataService;
        this.sysConfigService = sysConfigService;
        this.sysUserService = sysUserService;
        this.eduClassService = eduClassService;
        this.sysMessageService = sysMessageService;
    }

    @Override
    @Transactional
    public Long apply(LeaveApplyCreate dto) {
        // ① 身份推导：当前登录人 → 学生档案；没有档案 = 不是学生（或档案已删），一律拒绝
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可申请请假");
        }

        // ② 业务规则一：结束时间必须晚于开始时间（DTO 只能保证"非空"，保证不了"先后"）
        if (!dto.getStartTime().isBefore(dto.getEndTime())) {
            throw new BusinessException("请假结束时间必须晚于开始时间");
        }

        // ③ 业务规则二：请假类型必须是字典里存在且启用的值（防伪造编码）
        boolean typeValid = sysDictDataService.findByDictCode("leave_type").stream()
                .anyMatch(d -> d.getDictValue().equals(dto.getLeaveType()));
        if (!typeValid) {
            throw new BusinessException("请假类型不存在: " + dto.getLeaveType());
        }

        // ④ 组装实体：状态机初始流转 = 待辅导员审批
        //    （第 12 课：审批时再按天数与阈值 leave.maxDays 决定是否转入"待书记审批"）
        LeaveApply apply = new LeaveApply();
        apply.setStudentId(student.getId());
        apply.setLeaveType(dto.getLeaveType());
        apply.setStartTime(dto.getStartTime());
        apply.setEndTime(dto.getEndTime());
        apply.setDays(calcDays(dto.getStartTime(), dto.getEndTime()));
        apply.setReason(dto.getReason());
        apply.setStatus(LeaveStatus.PENDING_COUNSELOR.getCode());
        apply.setDeleted(0);
        apply.setCreateTime(LocalDateTime.now());
        leaveApplyMapper.insert(apply);   // useGeneratedKeys：自增主键回填到 apply.id
        return apply.getId();
    }

    @Override
    public PageResult<LeaveApplyVO> myPage(int pageNum, int pageSize) {
        // ① 身份推导（同 apply）：学生只能查自己——studentId 由登录态算出，前端传什么都不算数
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可查看请假记录");
        }

        // ② 分页兜底：非法值一律收敛到合理范围（全项目口径一致，架构文档 9.2）
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;

        // ③ 总数 + 当前页（XML 里 JOIN 字典表带出 leaveTypeText，一次查询避免 N+1）
        long total = leaveApplyMapper.findCountByStudentId(student.getId());
        List<LeaveApplyVO> records = leaveApplyMapper.findPageByStudentId(student.getId(), offset, pageSize);

        // ④ 状态码 → 文案翻译（编码入库、文案出库）
        records.forEach(vo -> vo.setStatusText(LeaveStatus.of(vo.getStatus()).getText()));
        return new PageResult<>(total, records);
    }

    /**
     * 学生撤回本人申请（整改 M-02：补齐 CANCELED 状态入口，否则该状态不可达）。
     *
     * 四道闸：① 登录态推导本人档案（非学生看不到任何申请）；② 申请属于本人（否则与不存在同 404 同文案，防探测）；
     * ③ 仅【待辅导员/待书记】可撤回（状态机 ALLOWED 是唯一权威）；④ CAS 改状态防与审批赛跑。
     */
    @Override
    @Transactional
    public void withdraw(Long applyId) {
        // ① 身份推导：当前登录人 → 学生档案；非学生没有"本人的申请"，一律按不存在处理
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + applyId);
        }
        // ② 存在性 + 归属校验：不属于本人与不存在同口径（404 同文案），不给"存在但无权"的探测信号
        LeaveApply apply = leaveApplyMapper.findById(applyId);
        if (apply == null || !apply.getStudentId().equals(student.getId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + applyId);
        }
        // ③ 仅待辅导员/待书记可撤回；已批准/已驳回/已撤销都是终态
        LeaveStatus current = LeaveStatus.of(apply.getStatus());
        if (current != LeaveStatus.PENDING_COUNSELOR && current != LeaveStatus.PENDING_SECRETARY) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不允许撤回: " + current.getText());
        }
        // 状态机转移合法性（枚举转移表是唯一权威）
        if (!current.canTransitTo(LeaveStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "状态流转不合法: " + current.getText() + " -> " + LeaveStatus.CANCELED.getText());
        }
        // ④ 状态 CAS（第 36 课）：影响行数 0 = 该申请已被并发审批/撤回 → 抛错让整个事务回滚
        if (leaveApplyMapper.updateStatusIf(applyId, current.getCode(), LeaveStatus.CANCELED.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理，请刷新后重试");
        }
        // ⑤ 站内通知本人（与业务同事务：业务回滚则消息不落库——不产生"假通知"）
        if (student.getUserId() != null) {
            sysMessageService.sendMessage(student.getUserId(), "请假申请已撤回",
                    "你的请假申请（ID=" + apply.getId() + "）已撤回。");
        }
    }

    // ===== 第 12 课：多级审批 =====

    @Override
    @Transactional
    public void approve(Long applyId, LeaveApproveCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 存在性 + 当前状态
        LeaveApply apply = leaveApplyMapper.findById(applyId);
        if (apply == null) throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + applyId);
        LeaveStatus current = LeaveStatus.of(apply.getStatus());
        boolean agree = Integer.valueOf(1).equals(dto.getResult());

        // ② 级别匹配：一级（待辅导员）只能辅导员批，二级（待书记）只能书记批；dean 恒放行（业务兜底）
        int level;
        LeaveStatus next;
        if (current == LeaveStatus.PENDING_COUNSELOR) {
            requireRole(userId, "counselor", "该申请当前由辅导员审批");
            level = 1;
            // 同意且超过阈值 → 转书记二级审批；否则直接批准
            next = agree ? (needSecretary(apply) ? LeaveStatus.PENDING_SECRETARY : LeaveStatus.APPROVED)
                         : LeaveStatus.REJECTED;
        } else if (current == LeaveStatus.PENDING_SECRETARY) {
            requireRole(userId, "secretary", "该申请需书记审批");
            level = 2;
            next = agree ? LeaveStatus.APPROVED : LeaveStatus.REJECTED;
        } else {
            throw new BusinessException("当前状态不允许审批: " + current.getText());
        }
        // ③ 状态机转移合法性（枚举转移表是唯一权威）
        if (!current.canTransitTo(next)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + next.getText());
        }

        // ④ 数据范围复核：只能批自己范围（本班/本院）的学生（踩坑 #22：写路径也要过数据权限）
        StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        if (student == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + apply.getStudentId());
        assertApproverScope(userId, student.getClassId(), applyId);

        // ⑤ 落审批记录（只增不改）+ 改状态——同一事务原子完成
        LeaveApprove record = new LeaveApprove();
        record.setApplyId(applyId);
        record.setApproveLevel(level);
        record.setApproverId(userId);
        record.setResult(dto.getResult());
        record.setOpinion(dto.getOpinion());
        record.setApproveTime(LocalDateTime.now());
        leaveApproveMapper.insert(record);
        // 状态 CAS（第 36 课）：影响行数 0 = 该申请已被并发审批 → 抛错让整个事务回滚（审批记录也不留）
        if (leaveApplyMapper.updateStatusIf(applyId, current.getCode(), next.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被审批，请刷新后重试");
        }

        // ⑥ 站内通知学生（与业务同事务：业务回滚则消息不落库——不产生"假通知"）
        notifyStudent(apply, next, dto.getOpinion());
    }

    @Override
    public PageResult<LeaveApplyVO> approvePage(LeaveApplyQuery query) {
        // ① 数据权限第一版：把"当前角色能看哪些行"翻译成查询条件（dean/书记本院/辅导员本班）
        applyScope(query);
        // 辅导员没带任何班 → 空页（空范围 ≠ 全范围，踩坑 #22）
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }
        // ② 分页兜底 + 只查未删除 + 算偏移量
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setDeleted(0);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ③ 总数 + 当前页（XML 三表 JOIN 一次带全展示字段，避免 N+1）
        long total = leaveApplyMapper.findCountByQuery(query);
        List<LeaveApplyVO> records = leaveApplyMapper.findByQuery(query);
        // ④ 状态码 → 文案翻译
        records.forEach(vo -> vo.setStatusText(LeaveStatus.of(vo.getStatus()).getText()));
        return new PageResult<>(total, records);
    }

    // ===== 第 44 课：审批记录时间线（请假审批详情弹窗，前端一次请求） =====

    @Override
    public List<LeaveApproveVO> approveRecords(Long applyId) {
        // ① 存在性 + 数据范围复核（审批列表同口径；越权按"不存在"处理——404 防探测）
        LeaveApply apply = leaveApplyMapper.findById(applyId);
        if (apply == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + applyId);
        }
        assertApplyVisible(apply);
        // ② 审批历史（JOIN sys_user 带出审批人姓名，时间正序：先辅导员后书记）
        List<LeaveApproveVO> records = leaveApproveMapper.findVoListByApplyId(applyId);
        // ③ 编码 → 文案翻译（级别/结论）
        records.forEach(vo -> {
            vo.setApproveLevelText(approveLevelText(vo.getApproveLevel()));
            vo.setResultText(approveResultText(vo.getResult()));
        });
        return records;
    }

    // ===== 第 12 课私有助手 =====

    /** 要求当前用户具备某角色（dean 恒放行——业务兜底；admin 只做系统管理），否则 403 */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean") && !roles.contains(roleCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /**
     * 审批记录读路径数据范围复核（第 44 课，与 applyScope 同口径）：
     * admin 全部 / dean·书记本院 / 辅导员本班；其余角色（含学生）不在审批详情可见范围内。
     * 越权不报 403 而是 404——防探测口径：别人范围内的单子对你而言"不存在"。
     */
    private void assertApplyVisible(LeaveApply apply) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        Long classId = student != null ? student.getClassId() : null;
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
        throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + apply.getId());
    }

    /** 审批级别码 → 文案：1辅导员 2书记（未知码返回 null，前端兜底显示码值） */
    private String approveLevelText(Integer level) {
        if (level == null) return null;
        if (level == 1) return "辅导员";
        if (level == 2) return "书记";
        return null;
    }

    /** 审批结果码 → 文案：1同意 0驳回（未知码返回 null） */
    private String approveResultText(Integer result) {
        if (result == null) return null;
        if (result == 1) return "同意";
        if (result == 0) return "驳回";
        return null;
    }

    /** 是否需书记二级审批：请假天数 > sys_config 参数 leave.maxDays（默认 3 天；解析失败兜底默认） */
    private boolean needSecretary(LeaveApply apply) {
        BigDecimal threshold = BigDecimal.valueOf(3);
        try {
            SysConfig cfg = sysConfigService.findByKey("leave.maxDays");
            if (cfg != null && cfg.getConfigValue() != null && !cfg.getConfigValue().isBlank()) {
                threshold = new BigDecimal(cfg.getConfigValue().trim());
            }
        } catch (NumberFormatException e) {
            log.warn("leave.maxDays 配置不是合法数字，使用默认值 3");
        }
        return apply.getDays().compareTo(threshold) > 0;
    }

    /**
     * 审批数据范围复核：dean/书记本院 / 辅导员本班（dean 功能上兜底放行，数据同样以本院为界；角色级别不满足的已在 requireRole 拦截）。
     *
     * 整改 H-15：范围外与"请假申请不存在"逐字同口径 404——单资源跨院/非本人在调用方看来就是"不存在"，
     * 403 会泄漏"这条申请存在但不属于你"的存在性信号（防探测）。角色/权限不足仍由 requireRole 抛 403。
     */
    private void assertApproverScope(Long userId, Long classId, Long applyId) {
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
        throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + applyId);
    }

    /** 审批列表数据范围：dean/书记本院 / 辅导员本班 / 其他角色空范围（-1 恒不匹配） */
    private void applyScope(LeaveApplyQuery query) {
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
        query.setCollegeId(-1L);
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * 【踩坑 #22 的"空范围 = 全范围"】XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 第 36 课：实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }

    /** 审批后站内通知学生（跨模块只走 SysMessageService 接口） */
    private void notifyStudent(LeaveApply apply, LeaveStatus next, String opinion) {
        StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        if (student == null) return;
        String title;
        String content;
        switch (next) {
            case APPROVED -> {
                title = "请假审批通过";
                content = "你的请假申请（ID=" + apply.getId() + "，共 " + apply.getDays() + " 天）已批准。";
            }
            case REJECTED -> {
                title = "请假申请被驳回";
                String tip = (opinion == null || opinion.isBlank()) ? "。" : "，意见：" + opinion;
                content = "你的请假申请（ID=" + apply.getId() + "）被驳回" + tip;
            }
            case PENDING_SECRETARY -> {
                title = "请假进入二级审批";
                content = "你的请假申请（ID=" + apply.getId() + "，共 " + apply.getDays() + " 天）超过 3 天，已转学工书记审批。";
            }
            default -> {
                return;
            }
        }
        sysMessageService.sendMessage(student.getUserId(), title, content);
    }

    /**
     * 计算请假天数：时长(分钟) ÷ 1440，按 0.5 天步进【向上取整】——不足半天按半天算。
     *
     * BigDecimal 三步（本课精度知识点）：
     *   ÷1440 得带小数的天数 → ×2 把 0.5 步进放大成整数步进 → CEILING 向上取整 → ÷2 还原
     * 例：6 小时=0.25 天 → 0.5 天；30 小时=1.25 天 → 1.5 天；48 小时=2.0 天 → 2.0 天
     */
    private BigDecimal calcDays(LocalDateTime start, LocalDateTime end) {
        long minutes = Duration.between(start, end).toMinutes();
        return BigDecimal.valueOf(minutes)
                .divide(BigDecimal.valueOf(1440), 2, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(2))
                .setScale(0, RoundingMode.CEILING)
                .divide(BigDecimal.valueOf(2));
    }
}
