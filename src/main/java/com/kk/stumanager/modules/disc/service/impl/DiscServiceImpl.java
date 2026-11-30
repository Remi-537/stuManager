package com.kk.stumanager.modules.disc.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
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
import com.kk.stumanager.modules.disc.entity.DiscAppeal;
import com.kk.stumanager.modules.disc.entity.DiscAppealStatus;
import com.kk.stumanager.modules.disc.entity.DiscCase;
import com.kk.stumanager.modules.disc.entity.DiscDecision;
import com.kk.stumanager.modules.disc.entity.DiscLevel;
import com.kk.stumanager.modules.disc.entity.DiscRemove;
import com.kk.stumanager.modules.disc.entity.DiscRemoveStatus;
import com.kk.stumanager.modules.disc.entity.DiscStatus;
import com.kk.stumanager.modules.disc.mapper.DiscAppealMapper;
import com.kk.stumanager.modules.disc.mapper.DiscCaseMapper;
import com.kk.stumanager.modules.disc.mapper.DiscDecisionMapper;
import com.kk.stumanager.modules.disc.mapper.DiscRemoveMapper;
import com.kk.stumanager.modules.disc.service.DiscService;
import com.kk.stumanager.modules.disc.vo.DiscAppealVO;
import com.kk.stumanager.modules.disc.vo.DiscCaseDetailVO;
import com.kk.stumanager.modules.disc.vo.DiscCaseVO;
import com.kk.stumanager.modules.disc.vo.DiscRemoveVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 违纪处分业务实现（登记/决定/子状态机；：申诉 + 解除申请，状态机闭环）。
 *
 * 关键设计（结合两课一起看）：
 * ① 写路径数据权限：登记/决定/生效/审批全部 assertStudentInScope 复核（边界场景 #22）；
 * ② 子状态机：决定（决定中→已生效→已解除）与解除申请（待审批→已批准/已驳回）各管各的转移表，
 *    批准解除时两层 canTransitTo 都过才联动（每个状态机只对自己的规则负责）；
 * ③ 同事务双写/三写：决定+事件状态+消息、审批+决定状态+消息，@Transactional 原子完成；
 * ④ 跨模块只走 Service 接口（模块边界规则，架构文档 5.2）。
 */
@Slf4j
@Service
public class DiscServiceImpl implements DiscService {

    private final DiscCaseMapper discCaseMapper;
    private final DiscDecisionMapper discDecisionMapper;
    private final DiscAppealMapper discAppealMapper;     // 申诉落库
    private final DiscRemoveMapper discRemoveMapper;     // 解除申请落库
    private final StuStudentService stuStudentService;   // 跨模块只走接口
    private final EduClassService eduClassService;       // 辅导员"本班"范围
    private final SysUserService sysUserService;         // 角色/学院归属
    private final SysMessageService sysMessageService;   // 处分通知学生

    public DiscServiceImpl(DiscCaseMapper discCaseMapper,
                           DiscDecisionMapper discDecisionMapper,
                           DiscAppealMapper discAppealMapper,
                           DiscRemoveMapper discRemoveMapper,
                           StuStudentService stuStudentService,
                           EduClassService eduClassService,
                           SysUserService sysUserService,
                           SysMessageService sysMessageService) {
        this.discCaseMapper = discCaseMapper;
        this.discDecisionMapper = discDecisionMapper;
        this.discAppealMapper = discAppealMapper;
        this.discRemoveMapper = discRemoveMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    @Override
    @Transactional
    public Long createCase(DiscCaseCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 身份闸：只有辅导员/书记/管理员能登记（Controller 注解是第一道闸，这里是第二道——Service 自保）
        requireAnyRole(userId, List.of("counselor", "secretary"), "仅辅导员/书记可登记违纪事件");
        // ② 学生档案存在性（跨模块走接口）
        StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + dto.getStudentId());
        }
        // ③ 写路径数据权限：只能登记自己范围内的学生（边界场景 #22；归属失败按"不存在"404，H-15）
        assertStudentInScope(userId, student.getClassId(), "学生档案不存在: id=" + dto.getStudentId());
        // ④ 业务规则：违纪发生时间不能晚于当前（"未来的违纪"不存在）
        if (dto.getOccurTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException("违纪发生时间不能晚于当前时间");
        }
        // ⑤ 组装实体：reporter 取登录态（谁登记的谁负责，审计链的起点）
        DiscCase discCase = new DiscCase();
        discCase.setStudentId(dto.getStudentId());
        discCase.setOccurTime(dto.getOccurTime());
        discCase.setLocation(dto.getLocation());
        discCase.setDescription(dto.getDescription());
        discCase.setReporterId(userId);
        discCase.setStatus(0);
        discCase.setDeleted(0);
        discCase.setCreateTime(LocalDateTime.now());
        discCaseMapper.insert(discCase);
        return discCase.getId();
    }

    @Override
    @Transactional
    public Long createDecision(Long caseId, DiscDecisionCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "仅书记/管理员可作出处分决定");
        // ① 事件存在性 + 状态机（事件侧）：0待处理才能做决定，1已处分拒绝——防重复处分
        DiscCase discCase = discCaseMapper.findByIdAny(caseId);
        if (discCase == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "违纪事件不存在: id=" + caseId);
        }
        if (discCase.getStatus() != null && discCase.getStatus() != 0) {
            throw new BusinessException("该事件已作出处分决定，不能重复处分");
        }
        // ② 写路径数据权限（越权按"事件不存在"404，H-15）
        StuStudent student = stuStudentService.findByIdAny(discCase.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + discCase.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId(), "违纪事件不存在: id=" + caseId);
        // ③ 级别合法性（DTO 限 0~5，枚举再收编一次——多层防御）
        DiscLevel level = DiscLevel.of(dto.getDiscLevel());
        // ④ 实际处分先进入决定中；无级别记录直接生效，同样参与评奖校验和申诉、解除流程。
        DiscDecision decision = new DiscDecision();
        decision.setCaseId(caseId);
        decision.setStudentId(discCase.getStudentId());
        decision.setDiscLevel(dto.getDiscLevel());
        boolean noPenalty = level == DiscLevel.NONE;
        decision.setDecisionNo(noPenalty ? null : dto.getDecisionNo());
        decision.setDecisionDate(dto.getDecisionDate());
        decision.setValidPeriod(noPenalty ? null : dto.getValidPeriod());
        decision.setStatus(noPenalty ? DiscStatus.EFFECTIVE.getCode() : DiscStatus.DRAFT.getCode());
        decision.setRemark(dto.getRemark());
        decision.setCreateTime(LocalDateTime.now());
        discDecisionMapper.insert(decision);
        // 事件侧改状态走 CAS（0待处理 → 1已处分 / 2已处理无处分）。
        // 原来是无条件 UPDATE：两个并发请求都能通过前面的"status==1 就拒绝"检查（都读到 0），
        // 于是各插一条处分决定、各发一条通知（disc_decision.case_id 没有唯一键兜底）。
        // CAS 返回 0 → 抛错，整个事务回滚，刚插的决定行也不会留下。
        if (discCaseMapper.updateStatusIf(caseId, 0, noPenalty ? 2 : 1) == 0) {
            throw new BusinessException("该事件已作出处分决定，不能重复处分");
        }
        // ⑤ 消息通知学生（与业务同事务：回滚则消息不落库）
        if (student.getUserId() != null) {
            sysMessageService.sendMessage(student.getUserId(),
                    noPenalty ? "违纪处理结果" : "违纪处分决定",
                    noPenalty ? "你的违纪事件已处理，处分级别：无，已生效并计入评奖资格校验，可按规定申诉或申请解除。"
                            : "你因违纪被作出处分决定（" + level.getText() + "，文号：" + dto.getDecisionNo() + "），如有异议可按规定申诉。");
        }
        return decision.getId();
    }

    @Override
    @Transactional
    public void effect(Long decisionId) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "仅书记/管理员可执行告知生效");
        // ① 存在性
        DiscDecision decision = discDecisionMapper.findById(decisionId);
        if (decision == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "处分决定不存在: id=" + decisionId);
        }
        // ② 子状态机：决定中 → 已生效（DiscStatus 转移表是唯一权威）
        DiscStatus current = DiscStatus.of(decision.getStatus());
        if (!current.canTransitTo(DiscStatus.EFFECTIVE)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + DiscStatus.EFFECTIVE.getText());
        }
        // ③ 写路径数据权限（越权按"决定不存在"404，H-15）
        StuStudent student = stuStudentService.findByIdAny(decision.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + decision.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId(), "处分决定不存在: id=" + decisionId);
        // ④ 状态流转 CAS（ M-03）：带读取时的 status 做前置条件，
        //    并发"告知生效"只有一方成功；0 行 → 400 回滚，且**只在 CAS 成功后才发通知**（不重复通知）。
        if (discDecisionMapper.updateStatusIf(decisionId, current.getCode(),
                DiscStatus.EFFECTIVE.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
        // ⑤ 消息通知（与业务同事务）；学生无登录账号则跳过，不让 NOT NULL 约束打回滚主事务
        if (student.getUserId() != null) {
            sysMessageService.sendMessage(student.getUserId(),
                    "处分已生效",
                    "你的处分决定（" + DiscLevel.of(decision.getDiscLevel()).getText() + "，文号：" + (decision.getDecisionNo() == null ? "无" : decision.getDecisionNo()) + "）已生效。");
        }
    }

    @Override
    public PageResult<DiscCaseVO> page(DiscCaseQuery query) {
        // ① 数据权限第一版：把"当前角色能看哪些行"翻译成查询条件
        applyScope(query);
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());   // 辅导员没带班 → 空页（空范围 ≠ 全范围）
        }
        // ② 分页兜底 + 只查未删除 + 算偏移量
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setDeleted(0);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ③ 总数 + 当前页（XML 四表 JOIN 一次带全展示字段，避免 N+1）
        long total = discCaseMapper.findCountByQuery(query);
        List<DiscCaseVO> records = discCaseMapper.findByQuery(query);
        // ④ 编码 → 文案翻译
        records.forEach(vo -> {
            vo.setStatusText(caseStatusText(vo.getStatus()));
            if (vo.getDiscLevel() != null) {
                vo.setDiscLevelText(DiscLevel.of(vo.getDiscLevel()).getText());
            }
            if (vo.getDecisionStatus() != null) {
                vo.setDecisionStatusText(DiscStatus.of(vo.getDecisionStatus()).getText());
            }
        });
        return new PageResult<>(total, records);
    }

    @Override
    public byte[] exportCases(DiscCaseQuery input) {
        // 只复制公开筛选字段，分页和客户端传入的内部权限字段均不可信。
        DiscCaseQuery query = new DiscCaseQuery();
        query.setKeyword(input.getKeyword());
        query.setStatus(input.getStatus());
        query.setFilterCollegeId(input.getFilterCollegeId());
        query.setFilterClassId(input.getFilterClassId());
        applyScope(query);
        List<DiscCaseVO> records = discCaseMapper.findByQuery(query);
        List<List<String>> head = List.of("事件编号", "学生", "班级", "发生时间", "地点", "违纪事实",
                "登记人", "事件状态", "处分级别", "处分文号", "决定状态", "登记时间")
                .stream().map(List::of).toList();
        List<List<Object>> rows = new java.util.ArrayList<>();
        for (DiscCaseVO row : records) {
            rows.add(java.util.Arrays.asList(row.getId(), row.getStudentName(), row.getClassName(),
                    row.getOccurTime() == null ? "" : row.getOccurTime().toString().replace('T', ' '),
                    row.getLocation(), row.getDescription(), row.getReporterName(), caseStatusText(row.getStatus()),
                    row.getDiscLevel() == null ? "" : DiscLevel.of(row.getDiscLevel()).getText(), row.getDecisionNo(),
                    row.getDecisionStatus() == null ? "" : DiscStatus.of(row.getDecisionStatus()).getText(),
                    row.getCreateTime() == null ? "" : row.getCreateTime().toString().replace('T', ' ')));
        }
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        com.alibaba.excel.EasyExcel.write(output).head(head)
                .registerWriteHandler(new com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy())
                .sheet("违纪事件").doWrite(rows);
        return output.toByteArray();
    }

    // ===== 事件详情聚合（查看详情弹窗，前端一次请求） =====

    @Override
    public DiscCaseDetailVO caseDetail(Long caseId) {
        // ① 存在性（XML 派生表只带出"最新决定"，多条决定不会放大成多行）
        DiscCaseVO base = discCaseMapper.findById(caseId);
        if (base == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "违纪事件不存在: id=" + caseId);
        }
        // ② 数据范围复核：本院/本班/本人（applyScope 同口径）；越权按"不存在"处理（404 防探测）
        assertCaseVisible(base);
        // ③ 聚合：列表字段 + 文案翻译直接沿用分页口径
        DiscCaseDetailVO vo = new DiscCaseDetailVO();
        BeanUtils.copyProperties(base, vo);
        vo.setStatusText(caseStatusText(vo.getStatus()));
        if (vo.getDiscLevel() != null) {
            vo.setDiscLevelText(DiscLevel.of(vo.getDiscLevel()).getText());
        }
        if (vo.getDecisionStatus() != null) {
            vo.setDecisionStatusText(DiscStatus.of(vo.getDecisionStatus()).getText());
        }
        // ④ 决定完整字段：取该事件最新一条决定（与 ① 的"最新决定"同一 MAX(id) 口径）
        DiscDecision decision = discDecisionMapper.findLatestByCaseId(caseId);
        if (decision != null) {
            vo.setDecisionDate(decision.getDecisionDate());
            vo.setValidPeriod(decision.getValidPeriod());
        }
        // ⑤ 申诉 / 解除申请记录（复用各自 VO，逐条翻译状态文案）
        List<DiscAppealVO> appeals = discAppealMapper.findVoListByCaseId(caseId);
        appeals.forEach(a -> a.setStatusText(DiscAppealStatus.of(a.getStatus()).getText()));
        vo.setAppeals(appeals);
        List<DiscRemoveVO> removes = discRemoveMapper.findVoListByCaseId(caseId);
        removes.forEach(r -> r.setStatusText(DiscRemoveStatus.of(r.getStatus()).getText()));
        vo.setRemoves(removes);
        return vo;
    }

    /**
     * 事件详情的读路径数据范围复核（applyScope 同口径：admin 全部 / dean·书记本院 /
     * 辅导员本班 / 学生本人）。越权不报 403 而是 404——防探测口径：别人的事件对你而言"不存在"。
     */
    private void assertCaseVisible(DiscCaseVO vo) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        StuStudent student = stuStudentService.findByIdAny(vo.getStudentId());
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
        StuStudent me = stuStudentService.findByUserId(userId);
        if (me != null && me.getId().equals(vo.getStudentId())) return;
        throw new BusinessException(ErrorCode.NOT_FOUND, "违纪事件不存在: id=" + vo.getId());
    }

    // ===== 申诉 + 解除申请 =====

    @Override
    @Transactional
    public Long appeal(DiscAppealCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 决定存在且已生效（只有生效的处分才能申诉——状态是业务前置条件）
        DiscDecision decision = discDecisionMapper.findById(dto.getDecisionId());
        if (decision == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "处分决定不存在: id=" + dto.getDecisionId());
        }
        if (DiscStatus.of(decision.getStatus()) != DiscStatus.EFFECTIVE) {
            throw new BusinessException("只有已生效的处分才能申诉，当前状态: " + DiscStatus.of(decision.getStatus()).getText());
        }
        // ② 身份：只能申诉自己的处分（档案由登录态推导，不信任前端 id）
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可申诉");
        }
        if (!student.getId().equals(decision.getStudentId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能申诉本人的处分决定");
        }
        // ③ 业务规则：一决定一待处理申诉，重复提交拦截
        if (discAppealMapper.findByDecisionId(dto.getDecisionId()) != null) {
            throw new BusinessException("该处分已提交申诉，请勿重复提交");
        }
        // ④ 落库 + 通知（同事务）
        DiscAppeal appeal = new DiscAppeal();
        appeal.setDecisionId(dto.getDecisionId());
        appeal.setStudentId(student.getId());
        appeal.setReason(dto.getReason());
        appeal.setStatus(DiscAppealStatus.PENDING.getCode());
        appeal.setCreateTime(LocalDateTime.now());
        // 【 M-05】"检查-插入"两步非原子：并发下两个请求都可能通过上面的判重，
        // 唯一键冲突兜底转 400；findByDecisionId 已加 ORDER BY/LIMIT 防多行 500。
        try {
            discAppealMapper.insert(appeal);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该处分已提交过申诉");
        }
        sysMessageService.sendMessage(userId, "申诉已提交",
                "你对处分决定（文号：" + (decision.getDecisionNo() == null ? "无" : decision.getDecisionNo()) + "）的申诉已提交，等待处理。");
        return appeal.getId();
    }

    @Override
    @Transactional
    public Long removeApply(DiscRemoveCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 决定存在且已生效
        DiscDecision decision = discDecisionMapper.findById(dto.getDecisionId());
        if (decision == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "处分决定不存在: id=" + dto.getDecisionId());
        }
        if (DiscStatus.of(decision.getStatus()) != DiscStatus.EFFECTIVE) {
            throw new BusinessException("只有已生效的处分才能申请解除，当前状态: " + DiscStatus.of(decision.getStatus()).getText());
        }
        // ② 身份：只能申请解除本人的处分
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可申请解除处分");
        }
        if (!student.getId().equals(decision.getStudentId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能申请解除本人的处分");
        }
        // ③ 业务规则：有"待审批/已批准"的申请就拒绝；驳回后允许重提（插新行，不复活旧记录——审计留痕）
        DiscRemove existing = discRemoveMapper.findByDecisionId(dto.getDecisionId());
        if (existing != null && existing.getStatus() != DiscRemoveStatus.REJECTED.getCode()) {
            throw new BusinessException("已有进行中的解除申请（驳回后可重新申请）");
        }
        // ④ 落库（待审批）+ 通知
        DiscRemove remove = new DiscRemove();
        remove.setDecisionId(dto.getDecisionId());
        remove.setStudentId(student.getId());
        remove.setReason(dto.getReason());
        remove.setStatus(DiscRemoveStatus.PENDING.getCode());
        remove.setCreateTime(LocalDateTime.now());
        // 【 M-05】同 appeal：检查-插入非原子，唯一键冲突兜底转 400（驳回后可重提，走新行）
        try {
            discRemoveMapper.insert(remove);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该处分已提交过解除申请");
        }
        sysMessageService.sendMessage(userId, "解除申请已提交",
                "你对处分（文号：" + (decision.getDecisionNo() == null ? "无" : decision.getDecisionNo()) + "）的解除申请已提交，等待审批。");
        return remove.getId();
    }

    @Override
    @Transactional
    public String approveRemove(Long removeId, DiscRemoveApproveCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 角色：解除审批由书记/院长执行（dean 兜底放行）
        requireRole(userId, "secretary", "仅书记/院长可审批解除申请");
        DiscRemove remove = discRemoveMapper.findById(removeId);
        if (remove == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "解除申请不存在: id=" + removeId);
        }
        // ② 状态机一（申请侧）：待审批 → 已批准/已驳回
        DiscRemoveStatus current = DiscRemoveStatus.of(remove.getStatus());
        boolean approve = Integer.valueOf(1).equals(dto.getResult());
        DiscRemoveStatus next = approve ? DiscRemoveStatus.APPROVED : DiscRemoveStatus.REJECTED;
        if (!current.canTransitTo(next)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + next.getText());
        }
        // ③ 数据权限：书记只能审批本院学生（写路径复核；越权按"申请不存在"404，H-15）
        StuStudent student = stuStudentService.findByIdAny(remove.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + remove.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId(), "解除申请不存在: id=" + removeId);
        // ④ 状态机二（决定侧）：批准时联动处分状态 已生效→已解除——两层校验都过才动手
        DiscDecision decision = discDecisionMapper.findById(remove.getDecisionId());
        if (decision == null) {
            // 原来没判空就 decision.getStatus()，脏数据（决定被物理删）会 NPE → 500
            throw new BusinessException(ErrorCode.NOT_FOUND, "处分决定不存在: id=" + remove.getDecisionId());
        }
        if (approve) {
            DiscStatus dCurrent = DiscStatus.of(decision.getStatus());
            if (!dCurrent.canTransitTo(DiscStatus.REMOVED)) {
                throw new BusinessException("决定当前状态不允许解除: " + dCurrent.getText());
            }
            // CAS：并发两次"批准解除"只有一方生效
            if (discDecisionMapper.updateStatusIf(decision.getId(), dCurrent.getCode(), DiscStatus.REMOVED.getCode()) == 0) {
                throw new BusinessException("该处分决定已被处理，请刷新后重试");
            }
        }
        // ⑤ 申请侧落状态 + 回填审批信息（同表回填模式：审批轮数一，无需子表）+ 通知
        // updateApprove 带 status=0 前置条件（CAS），0 行 = 已被并发审批 → 报错回滚
        if (discRemoveMapper.updateApprove(removeId, next.getCode(), userId, LocalDateTime.now(), dto.getRemark()) == 0) {
            throw new BusinessException("该申请已被处理，请刷新后重试");
        }
        sysMessageService.sendMessage(student.getUserId(),
                approve ? "处分已解除" : "解除申请被驳回",
                approve ? "你的处分（文号：" + (decision.getDecisionNo() == null ? "无" : decision.getDecisionNo()) + "）已解除。"
                        : "你的解除申请（处分文号：" + (decision.getDecisionNo() == null ? "无" : decision.getDecisionNo()) + "）被驳回"
                          + (dto.getRemark() == null || dto.getRemark().isBlank() ? "。" : "，意见：" + dto.getRemark()));
        return next.getText();
    }

    // ===== 处理申诉 + 两个审批列表 =====

    @Override
    @Transactional
    public String handleAppeal(Long appealId, DiscAppealHandleCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "仅书记/院长可处理申诉");
        DiscAppeal appeal = discAppealMapper.findById(appealId);
        if (appeal == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申诉不存在: id=" + appealId);
        }
        DiscAppealStatus current = DiscAppealStatus.of(appeal.getStatus());
        if (current != DiscAppealStatus.PENDING) {
            throw new BusinessException("当前状态不允许处理: " + current.getText());
        }
        // 数据权限：书记只能处理本院学生的申诉（写路径复核；越权按"申诉不存在"404，H-15）
        StuStudent student = stuStudentService.findByIdAny(appeal.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + appeal.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId(), "申诉不存在: id=" + appealId);

        boolean maintain = Integer.valueOf(1).equals(dto.getResult());   // 1维持原决定 0撤销处分
        // 撤销处分：联动决定状态机 已生效→已解除（与 approveRemove 同款衔接）
        // 【修正】原来写成"能改就改、不能改就跳过"，却仍然把申诉置为已处理、
        //   并给学生发"处分已撤销"的通知 —— 决定其实还是"已生效"，属于**静默失败 + 错误结论**。
        //   现在与 approveRemove 对齐：决定不存在 → 404，状态不允许 → 400，先联动成功再落申诉结果。
        if (!maintain) {
            DiscDecision decision = discDecisionMapper.findById(appeal.getDecisionId());
            if (decision == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "处分决定不存在: id=" + appeal.getDecisionId());
            }
            DiscStatus dCurrent = DiscStatus.of(decision.getStatus());
            if (!dCurrent.canTransitTo(DiscStatus.REMOVED)) {
                throw new BusinessException("决定当前状态不允许撤销: " + dCurrent.getText());
            }
            if (discDecisionMapper.updateStatusIf(decision.getId(), dCurrent.getCode(), DiscStatus.REMOVED.getCode()) == 0) {
                throw new BusinessException("该处分决定已被处理，请刷新后重试");
            }
        } else {
            // 【 M-06】维持原决定分支必须校验决定状态：
            //   决定若已被解除(2)（解除审批或另一次申诉撤销联动），再"维持"就是伪结论 → 400。
            DiscDecision decision = discDecisionMapper.findById(appeal.getDecisionId());
            if (decision == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "处分决定不存在: id=" + appeal.getDecisionId());
            }
            if (DiscStatus.of(decision.getStatus()) != DiscStatus.EFFECTIVE) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "该处分决定已变更，无法维持，请刷新后重试");
            }
        }
        // 申诉落处理结果（同表回填，带 status=0 前置条件做 CAS）+ 通知学生
        if (discAppealMapper.updateHandle(appealId, DiscAppealStatus.HANDLED.getCode(), userId, LocalDateTime.now(), dto.getRemark()) == 0) {
            throw new BusinessException("该申诉已被处理，请刷新后重试");
        }
        String remarkTip = (dto.getRemark() == null || dto.getRemark().isBlank()) ? "" : "（" + dto.getRemark() + "）";
        sysMessageService.sendMessage(student.getUserId(),
                maintain ? "申诉处理结果：维持原决定" : "申诉成功：处分已撤销",
                maintain ? "你的申诉已处理：维持原处分决定" + remarkTip : "你的申诉已通过，处分已撤销" + remarkTip);
        return maintain ? "已维持原决定" : "已撤销处分";
    }

    @Override
    public PageResult<DiscAppealVO> appealPage(DiscAppealQuery query) {
        applyAppealScope(query);
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = discAppealMapper.findCountByQuery(query);
        List<DiscAppealVO> records = discAppealMapper.findByQuery(query);
        records.forEach(vo -> vo.setStatusText(DiscAppealStatus.of(vo.getStatus()).getText()));
        return new PageResult<>(total, records);
    }

    @Override
    public PageResult<DiscRemoveVO> removePage(DiscRemoveQuery query) {
        applyRemoveScope(query);
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = discRemoveMapper.findCountByQuery(query);
        List<DiscRemoveVO> records = discRemoveMapper.findByQuery(query);
        records.forEach(vo -> vo.setStatusText(DiscRemoveStatus.of(vo.getStatus()).getText()));
        return new PageResult<>(total, records);
    }

    /** 申诉列表数据范围：dean/书记本院 / 学生本人（其他角色空范围） */
    private void applyAppealScope(DiscAppealQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            // 未配置归属学院 → -1（空范围恒不匹配，绝不放行为"全部"——边界场景 #22）
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    /** 解除申请列表数据范围：与申诉同规则 */
    private void applyRemoveScope(DiscRemoveQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            // 未配置归属学院 → -1（空范围恒不匹配，绝不放行为"全部"——边界场景 #22）
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    // ============================================================
    // 方法 13：hasActiveDiscipline —— 跨模块资格校验入口（为 award 开放）
    // ============================================================
    @Override
    public boolean hasActiveDiscipline(Long studentId) {

        // ── 只数数量，不做鉴权（调用方已在自己的权限管道里校验过）────
        // 【维护约束】跨模块方法返回"事实"（有没有处分），不返回"该不该评奖"——
        // 业务规则（有处分就不能评奖）属于调用方（award）的领域知识，
        // disc 只负责回答"这个学生现在有没有未解除的处分"。**谁的业务规则谁负责**。
        return discDecisionMapper.countActiveByStudent(studentId) > 0;
    }

    // ===== 私有助手 =====

    /** 要求当前用户具备某角色（dean 恒放行——业务兜底；admin 只做系统管理），否则 403 */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean") && !roles.contains(roleCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /** 多角色闸：admin/dean 恒放行；命中任一角色即放行（书记可登记违纪事件） */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /**
     * 写路径数据范围复核：dean/书记本院 / 辅导员本班（dean 功能上兜底放行，数据同样以本院为界）。
     *
     * 【 H-15 越权口径】功能权限（角色）不足仍 403；资源归属失败（本院/本班之外）
     * 改为与"不存在"同文案的 404——不向越权者泄漏"资源存在但不属于你"。
     *
     * @param notFoundMessage 资源不存在时的文案，由调用方按业务对象传入（如"违纪事件不存在: id="）
     */
    private void assertStudentInScope(Long userId, Long classId, String notFoundMessage) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        boolean hasScopeRole = roles.contains("admin") || roles.contains("dean")
                || roles.contains("secretary") || roles.contains("counselor");
        if (!hasScopeRole) {
            // 角色不符 = 缺少功能权限点 → 仍 403（资源归属失败才是 404）
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该学生");
        }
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
        throw new BusinessException(ErrorCode.NOT_FOUND, notFoundMessage);
    }

    /** 违纪事件状态文案（0待处理 / 1已处分 / 2已处理无处分），编码入库、文案出库。 */
    private String caseStatusText(Integer status) {
        if (Integer.valueOf(2).equals(status)) return "已处理（无处分）";
        return Integer.valueOf(1).equals(status) ? "已处分" : "待处理";
    }

    /** 查询数据范围：dean/书记本院 / 辅导员本班 / 学生本人（无档案或空范围 = 空结果，绝不放行全部） */
    private void applyScope(DiscCaseQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            // 未配置归属学院 → -1（空范围恒不匹配，绝不放行为"全部"——边界场景 #22）
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(classScopeOrNone(userId));
            return;
        }
        // student 角色（及一切其他角色）：只能看自己的事件——studentId = 登录人对应的档案 id
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * 【边界场景 #22 的"空范围 = 全范围"】XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }
}
