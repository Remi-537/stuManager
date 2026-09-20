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
import com.kk.stumanager.modules.leave.entity.LeaveFlowLevel;
import com.kk.stumanager.modules.leave.entity.LeaveStatus;
import com.kk.stumanager.modules.leave.mapper.LeaveApproveMapper;
import com.kk.stumanager.modules.leave.mapper.LeaveApplyMapper;
import com.kk.stumanager.modules.leave.service.LeaveApplyService;
import com.kk.stumanager.modules.leave.service.LeaveFlowLevelService;
import com.kk.stumanager.modules.leave.vo.LeaveApplyVO;
import com.kk.stumanager.modules.leave.vo.LeaveApproverVO;
import com.kk.stumanager.modules.leave.vo.LeaveApproveVO;
import com.kk.stumanager.modules.leave.vo.LeaveFlowLevelVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysDictDataService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.RoleUserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    // ===== 第 57 课：审批流程改为"多层级可配置"（leave_flow_level 表，管理员在系统管理页维护）=====
    //
    // 状态机管"结论"（审批中/已批准/已驳回/已撤销），级别管"走到第几步"（current_level）。
    // 因此层级可以任意增减，不需要为每一级新增一个状态码。

    /** 角色闸里硬编码的两个兜底角色：admin 系统最高权限、dean 业务兜底 —— 与配置无关，不可关掉 */
    private static final String ROLE_ADMIN = "admin";
    private static final String ROLE_DEAN = "dean";
    private static final String ROLE_COUNSELOR = "counselor";

    private final LeaveApplyMapper leaveApplyMapper;
    private final LeaveApproveMapper leaveApproveMapper; // 审批留痕（第 12 课）
    private final StuStudentService stuStudentService;   // 跨模块只走接口（模块边界规则）
    private final SysDictDataService sysDictDataService; // 请假类型必须来自字典（系统唯一权威）
    private final SysUserService sysUserService;         // 角色/用户信息（审批级别与数据范围）
    private final SysRoleService sysRoleService;         // 角色编码 → 角色名称（文案出库）
    private final LeaveFlowLevelService leaveFlowLevelService; // 审批层级配置（第 57 课）
    private final EduClassService eduClassService;       // 辅导员"本班"范围（第 12 课）
    private final SysMessageService sysMessageService;   // 审批结果站内通知（第 12 课）

    public LeaveApplyServiceImpl(LeaveApplyMapper leaveApplyMapper,
                                 LeaveApproveMapper leaveApproveMapper,
                                 StuStudentService stuStudentService,
                                 SysDictDataService sysDictDataService,
                                 SysUserService sysUserService,
                                 SysRoleService sysRoleService,
                                 LeaveFlowLevelService leaveFlowLevelService,
                                 EduClassService eduClassService,
                                 SysMessageService sysMessageService) {
        this.leaveApplyMapper = leaveApplyMapper;
        this.leaveApproveMapper = leaveApproveMapper;
        this.stuStudentService = stuStudentService;
        this.sysDictDataService = sysDictDataService;
        this.sysUserService = sysUserService;
        this.sysRoleService = sysRoleService;
        this.leaveFlowLevelService = leaveFlowLevelService;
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

        // ④ 组装实体：状态机初始流转 = 审批中（第 1 级）
        //    （第 57 课：走到第几级由 leave_flow_level 配置决定，同意时若超过本级天数上限则级别 +1）
        LeaveApply apply = new LeaveApply();
        apply.setStudentId(student.getId());
        apply.setLeaveType(dto.getLeaveType());
        apply.setStartTime(dto.getStartTime());
        apply.setEndTime(dto.getEndTime());
        apply.setDays(calcDays(dto.getStartTime(), dto.getEndTime()));
        apply.setReason(dto.getReason());
        apply.setStatus(LeaveStatus.PENDING.getCode());
        apply.setCurrentLevel(1);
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

        // ④ 状态码 → 文案翻译（编码入库、文案出库）；审批中的单额外带出"当前级别"文案
        records.forEach(vo -> {
            vo.setStatusText(LeaveStatus.of(vo.getStatus()).getText());
            fillLevelText(vo);
        });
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
        // ③ 仅"审批中"可撤回（不论走到第几级）；已批准/已驳回/已撤销都是终态
        LeaveStatus current = LeaveStatus.of(apply.getStatus());
        if (current != LeaveStatus.PENDING) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不允许撤回: " + current.getText());
        }
        // 状态机转移合法性（枚举转移表是唯一权威）
        if (!current.canTransitTo(LeaveStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "状态流转不合法: " + current.getText() + " -> " + LeaveStatus.CANCELED.getText());
        }
        // ④ 状态 + 级别 CAS（第 36/57 课）：影响行数 0 = 该申请已被并发审批/撤回 → 抛错让整个事务回滚
        int level = levelOf(apply);
        if (leaveApplyMapper.updateStatusIf(applyId, current.getCode(), LeaveStatus.CANCELED.getCode(),
                level, level) == 0) {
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

        // ② 只有"审批中"可批（终态一律拒绝）
        if (current != LeaveStatus.PENDING) {
            throw new BusinessException("当前状态不允许审批: " + current.getText());
        }

        // ③ 当前级别 + 角色闸：这一级配置了哪些角色，谁才能批（dean/admin 兜底放行）
        int level = levelOf(apply);
        LeaveFlowLevel levelConfig = leaveFlowLevelService.findLevel(level);
        if (levelConfig == null) {
            // 配置被删到没有这一级 → 明的报错，而不是静默放过或永久卡单
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "审批流程未配置第 " + level + " 级，请联系管理员在「请假流程配置」中维护");
        }
        requireRole(userId, leaveFlowLevelService.roleCodesOf(level), level);

        // ④ 同意后去哪个状态：未超过本级天数上限 → 批准；超过且还有下一级 → 升级（状态仍是审批中）
        LeaveStatus next;
        int nextLevel = level;
        if (!agree) {
            next = LeaveStatus.REJECTED;
        } else {
            BigDecimal maxDays = levelConfig.getMaxDays();
            boolean escalate = maxDays != null && apply.getDays().compareTo(maxDays) > 0;
            LeaveFlowLevel nextConfig = escalate ? leaveFlowLevelService.findLevel(level + 1) : null;
            if (nextConfig != null) {
                next = LeaveStatus.PENDING;   // 升级不是状态转移，只是级别 +1
                nextLevel = level + 1;
            } else {
                next = LeaveStatus.APPROVED;
            }
        }
        // ⑤ 状态机转移合法性（枚举转移表是唯一权威）。
        //    注意：升级到下一级时 next == current（都是"审批中"）——所以只在**结论发生变化**时校验转移表；
        //    级别推进的合法性由"配置里确实存在下一级" + (状态,级别) 双重 CAS 保证。
        if (next != current && !current.canTransitTo(next)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + next.getText());
        }

        // ⑥ 数据范围复核：只能批自己范围（本班/本院）的学生（踩坑 #22：写路径也要过数据权限）
        StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        if (student == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + apply.getStudentId());
        assertApproverScope(userId, student.getClassId(), applyId);

        // ⑦ 落审批记录（只增不改）+ 改状态/级别——同一事务原子完成
        LeaveApprove record = new LeaveApprove();
        record.setApplyId(applyId);
        record.setApproveLevel(level);
        record.setApproverId(userId);
        record.setResult(dto.getResult());
        record.setOpinion(dto.getOpinion());
        record.setApproveTime(LocalDateTime.now());
        leaveApproveMapper.insert(record);
        // 状态 + 级别 CAS（第 36/57 课）：影响行数 0 = 该申请已被并发处理 → 抛错回滚（审批记录也不留）
        if (leaveApplyMapper.updateStatusIf(applyId, current.getCode(), next.getCode(), level, nextLevel) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被审批，请刷新后重试");
        }

        // ⑧ 站内通知学生（与业务同事务：业务回滚则消息不落库——不产生"假通知"）
        notifyStudent(apply, next, nextLevel, dto.getOpinion());
    }

    @Override
    public PageResult<LeaveApplyVO> approvePage(LeaveApplyQuery query) {
        // ① 数据权限第一版：把"当前角色能看哪些行"翻译成查询条件（dean/书记本院/辅导员本班）
        applyScope(query);
        // ①' 第 57 课："只看该我批的" —— 按配置把"我的角色"翻译成级别集合（层级可配，不能写死 1/2 级）
        if (Boolean.TRUE.equals(query.getMine())) {
            List<String> myRoles = sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
            List<Integer> myLevels = (myRoles.contains(ROLE_ADMIN) || myRoles.contains(ROLE_DEAN))
                    ? allLevelNos()
                    : leaveFlowLevelService.levelNosForRoles(myRoles);
            // 没有任何级别由我负责 → 空页（空集合不能当成"不过滤"，否则会看到别人该批的单）
            query.setCurrentLevels(myLevels.isEmpty() ? List.of(-1) : myLevels);
            query.setStatus(LeaveStatus.PENDING.getCode());
        }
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
        // ④ 状态/级别 → 文案翻译 + 按钮可用性（后端算好，前端不重复实现角色判断）
        records.forEach(vo -> {
            vo.setStatusText(LeaveStatus.of(vo.getStatus()).getText());
            fillLevelText(vo);
            vo.setCanApprove(canApproveNow(vo));
        });
        return new PageResult<>(total, records);
    }

    /** 全部级别序号（1..max）；无配置时返回空列表（调用方需按空集合处理） */
    private List<Integer> allLevelNos() {
        int max = leaveFlowLevelService.maxLevelNo();
        List<Integer> list = new ArrayList<>();
        for (int i = 1; i <= max; i++) list.add(i);
        return list;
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

    // ===== 第 56 课：可配置审批流程 + "有权限审批人"名单 =====

    /**
     * 某单**有权限审批的人**（不是"谁批过"）。
     *
     * 名单 = ① 该级别**配置的审批角色**对应的人（按各自数据范围取：辅导员=本班、院长/书记=本院、管理员=全量）
     *       ② 角色闸里恒放行的兜底角色（dean / admin）—— 必须列出来，否则"名单"会误导用户。
     *
     * 可见性：本人 或 审批数据范围内；越权与不存在同口径 404（防探测）。
     */
    @Override
    public List<LeaveApproverVO> approvers(Long applyId) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 存在性
        LeaveApply apply = leaveApplyMapper.findById(applyId);
        if (apply == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "请假申请不存在: id=" + applyId);
        }
        StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + apply.getStudentId());
        }
        // ② 可见性：学生看自己的单；审批人看范围内的单；其余按"不存在"处理
        if (!userId.equals(student.getUserId())) {
            assertApplyVisible(apply);
        }

        // ③ 角色编码 → 角色名称（文案出库：sys_role.role_name 是唯一权威）
        Map<String, String> roleNames = new LinkedHashMap<>();
        for (SysRole role : sysRoleService.findAll()) {
            if (role.getRoleCode() != null && role.getRoleName() != null) {
                roleNames.putIfAbsent(role.getRoleCode(), role.getRoleName());
            }
        }

        // ④ 学生所在班级 / 学院 —— 决定"本院"范围的人是谁
        EduClassVO clazz = student.getClassId() == null ? null : eduClassService.findById(student.getClassId());
        Long collegeId = clazz == null ? null : clazz.getCollegeId();

        List<LeaveApproverVO> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();   // key = level + '-' + userId：同一个人不重复出现
        // ⑤ 第 57 课：层级可配 ⇒ 按配置的**每一级**分别取人（前端据此渲染 N 个审批节点）
        for (LeaveFlowLevelVO config : leaveFlowLevelService.listLevels()) {
            collectApprovers(list, seen, config.getLevelNo(), config.getRoleCodes(), clazz, collegeId, roleNames);
        }
        return list;
    }

    /**
     * 收集某一级别的可审批人。
     *
     * 【为什么按角色分别取人，而不是"按学院捞一把"】各角色的数据范围规则不同：
     *   counselor → 只有**该生所在班级的辅导员**能批（别的辅导员带别的班，批不了这条单）
     *   dean / secretary / 其他院级角色 → 该生所在**学院**的同角色用户
     *   admin → 全部管理员（范围=全量；其 college_id 可能为 null，不能按学院过滤）
     * 最后补上角色闸的兜底角色（院长 / 管理员），保证"名单 = 真能批的人"。
     */
    private void collectApprovers(List<LeaveApproverVO> out, Set<String> seen, int level, List<String> roleCodes,
                                  EduClassVO clazz, Long collegeId, Map<String, String> roleNames) {
        // 级别文案统一走配置服务（如 第1级 · 辅导员）——与审批留痕、页签保持同一口径
        String levelLabel = leaveFlowLevelService.levelText(level);
        for (String code : roleCodes) {
            if (ROLE_COUNSELOR.equals(code)) {
                // 本班范围：只认班级上绑定的辅导员
                if (clazz == null || clazz.getCounselorId() == null) continue;
                SysUser counselor = sysUserService.findByIdAny(clazz.getCounselorId());
                if (counselor == null) continue;
                addApprover(out, seen, level, code, roleNames, counselor.getId(), counselor.getRealName(),
                        "本班辅导员", 0, levelLabel);
                continue;
            }
            boolean global = ROLE_ADMIN.equals(code);
            if (!global && collegeId == null) continue;   // 学生未分班/班级无学院 → 本院范围无法确定
            for (RoleUserVO user : sysUserService.findRoleUsers(List.of(code), global ? null : collegeId)) {
                addApprover(out, seen, level, user.getRoleCode(), roleNames, user.getUserId(), user.getRealName(),
                        global ? "系统管理员" : "本院" + roleNameText(roleNames, code), 0, levelLabel);
            }
        }
        // 兜底①：院长（角色闸恒放行，数据范围本院）
        if (collegeId != null) {
            for (RoleUserVO user : sysUserService.findRoleUsers(List.of(ROLE_DEAN), collegeId)) {
                addApprover(out, seen, level, user.getRoleCode(), roleNames, user.getUserId(), user.getRealName(),
                        "本院院长（兜底）", 1, levelLabel);
            }
        }
        // 兜底②：系统管理员（角色闸恒放行，数据范围全量）
        for (RoleUserVO user : sysUserService.findRoleUsers(List.of(ROLE_ADMIN), null)) {
            addApprover(out, seen, level, user.getRoleCode(), roleNames, user.getUserId(), user.getRealName(),
                    "系统管理员（兜底）", 1, levelLabel);
        }
    }

    /** 组装一条可审批人（去重 + 级别文案 + 角色文案） */
    private void addApprover(List<LeaveApproverVO> out, Set<String> seen, int level, String roleCode,
                             Map<String, String> roleNames, Long userId, String realName,
                             String sourceText, int fallback, String levelLabel) {
        if (userId == null) return;
        String key = level + "-" + userId;
        if (!seen.add(key)) return;
        LeaveApproverVO vo = new LeaveApproverVO();
        vo.setLevel(level);
        vo.setLevelText(levelLabel);
        vo.setRoleCode(roleCode);
        vo.setRoleText(roleNameText(roleNames, roleCode));
        vo.setUserId(userId);
        vo.setRealName(realName);
        vo.setSourceText(sourceText);
        vo.setFallback(fallback);
        out.add(vo);
    }

    /** 角色编码 → 角色名（查不到就退回编码本身，前端至少能显示一个可辨识的值） */
    private String roleNameText(Map<String, String> roleNames, String roleCode) {
        String name = roleNames.get(roleCode);
        return (name == null || name.isBlank()) ? roleCode : name;
    }

    // ===== 第 12 课私有助手 =====

    /**
     * 审批人资格闸（第 57 课：角色来自层级配置 leave_flow_level）。
     *
     * 判定顺序：
     *   ① admin（系统最高权限）/ dean（业务兜底）恒放行 —— 硬编码，配置改不掉（否则可能把流程配成没人能批）；
     *   ② 否则看当前用户是否持有**本级配置的审批角色**（如"第 2 级 = 学工书记、院长"）；
     *   ③ 不匹配 → 403，并明说这一级配的是谁。
     *
     * ⚠️ 这里只判"角色"，"这条单归不归他管"由 assertApproverScope 数据范围复核兜底。
     */
    private void requireRole(Long userId, List<String> levelRoleCodes, int level) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains(ROLE_ADMIN) || roles.contains(ROLE_DEAN)) return;
        if (levelRoleCodes.stream().noneMatch(roles::contains)) {
            throw new BusinessException(ErrorCode.FORBIDDEN,
                    "该申请当前处于第 " + level + " 级审批（" + leaveFlowLevelService.levelText(level) + "）");
        }
    }

    /** 单据当前审批级别（历史数据 current_level 为空时按第 1 级处理） */
    private int levelOf(LeaveApply apply) {
        return apply.getCurrentLevel() == null ? 1 : apply.getCurrentLevel();
    }

    /** 列表/详情回填："审批中"的单带上当前级别文案（如 第1级 · 辅导员） */
    private void fillLevelText(LeaveApplyVO vo) {
        if (vo.getCurrentLevel() == null) return;
        vo.setCurrentLevelText(leaveFlowLevelService.levelText(vo.getCurrentLevel()));
        if (vo.getStatus() != null && vo.getStatus() == LeaveStatus.PENDING.getCode()) {
            vo.setStatusText(LeaveStatus.PENDING.getText() + "（" + vo.getCurrentLevelText() + "）");
        }
    }

    /**
     * 当前登录人此刻能否审批这一单（按钮显隐用，非安全边界）。
     *
     * 与 approve() 的判定保持一致：状态=审批中 + 本级角色 ∩ 我的角色 ≠ ∅（院长/管理员兜底可批）。
     */
    private boolean canApproveNow(LeaveApplyVO vo) {
        if (vo.getStatus() == null || vo.getStatus() != LeaveStatus.PENDING.getCode()) return false;
        int level = vo.getCurrentLevel() == null ? 1 : vo.getCurrentLevel();
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> myRoles = sysUserService.findRoleCodes(userId);
        if (myRoles.contains(ROLE_ADMIN) || myRoles.contains(ROLE_DEAN)) return true;
        List<String> levelRoles = leaveFlowLevelService.roleCodesOf(level);
        return levelRoles.stream().anyMatch(myRoles::contains);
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
        // 第 57 课：层级可配 ⇒ 文案必须按配置生成（如 第1级 · 辅导员 / 第3级 · 院长），不能再写死
        return leaveFlowLevelService.levelText(level);
    }

    /** 审批结果码 → 文案：1同意 0驳回（未知码返回 null） */
    private String approveResultText(Integer result) {
        if (result == null) return null;
        if (result == 1) return "同意";
        if (result == 0) return "驳回";
        return null;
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
    private void notifyStudent(LeaveApply apply, LeaveStatus next, int nextLevel, String opinion) {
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
            case PENDING -> {
                // 第 57 课：层级可配 ⇒ 文案按配置生成，不再写死"超过 3 天转学工书记"
                title = "请假进入下一级审批";
                content = "你的请假申请（ID=" + apply.getId() + "，共 " + apply.getDays()
                        + " 天）已进入" + leaveFlowLevelService.levelText(nextLevel) + "。";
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
