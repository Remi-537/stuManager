package com.kk.stumanager.module.disc.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.disc.dto.DiscCaseCreate;
import com.kk.stumanager.module.disc.dto.DiscCaseQuery;
import com.kk.stumanager.module.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.module.disc.entity.DiscCase;
import com.kk.stumanager.module.disc.entity.DiscDecision;
import com.kk.stumanager.module.disc.entity.DiscLevel;
import com.kk.stumanager.module.disc.entity.DiscStatus;
import com.kk.stumanager.module.disc.mapper.DiscCaseMapper;
import com.kk.stumanager.module.disc.mapper.DiscDecisionMapper;
import com.kk.stumanager.module.disc.service.DiscService;
import com.kk.stumanager.module.disc.vo.DiscCaseVO;
import com.kk.stumanager.module.student.entity.StuStudent;
import com.kk.stumanager.module.student.service.EduClassService;
import com.kk.stumanager.module.student.service.StuStudentService;
import com.kk.stumanager.module.student.vo.EduClassVO;
import com.kk.stumanager.module.system.entity.SysUser;
import com.kk.stumanager.module.system.service.SysMessageService;
import com.kk.stumanager.module.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 违纪处分业务实现（第 13 课：审计类模块第一讲）。
 *
 * 本课新知识点（注释即讲义，逐个吃透）：
 * ① 【写路径数据权限】createCase/createDecision 都要 assertStudentInScope 复核
 *    ——不能只信前端传的 studentId（踩坑 #22：写路径与读路径同一把尺子）；
 * ② 【子状态机】决定的状态流转用 DiscStatus 转移表校验（决定中→已生效），
 *    事件的状态是简单标志位（0→1），"该用状态机时用状态机，该用标志位时用标志位"；
 * ③ 【同事务双写】createDecision = 插决定 + 改事件状态 + 发消息，@Transactional 原子完成
 *    ——任一步失败整体回滚，不会出现"有决定但事件还待处理"的中间态；
 * ④ 【跨模块只走 Service 接口】本模块只注入 StuStudentService/EduClassService/SysMessageService，
 *    不碰任何别的模块的 Mapper（模块边界规则，架构文档 5.2）；
 * ⑤ 【防御式编程】of() 抛异常、canTransitTo 先判空、null 与 0 语义区分——层层设防。
 */
@Slf4j
@Service
public class DiscServiceImpl implements DiscService {

    private final DiscCaseMapper discCaseMapper;
    private final DiscDecisionMapper discDecisionMapper;
    private final StuStudentService stuStudentService;   // 跨模块只走接口
    private final EduClassService eduClassService;       // 辅导员"本班"范围
    private final SysUserService sysUserService;         // 角色/学院归属
    private final SysMessageService sysMessageService;   // 处分通知学生

    /**
     * 【知识点】构造器注入 vs 字段注入：
     * 构造器注入（本类写法）是 Spring 官方推荐——依赖在创建时就必须齐备，字段 final 保证不可变，
     * 测试时也容易传 mock。字段注入（@Autowired 在字段上）只有"打破自引用循环"这类特殊场景才用
     * （回忆第 10 课 StuStudentServiceImpl 的 @Lazy 自注入——那是例外不是常态）。
     */
    public DiscServiceImpl(DiscCaseMapper discCaseMapper,
                           DiscDecisionMapper discDecisionMapper,
                           StuStudentService stuStudentService,
                           EduClassService eduClassService,
                           SysUserService sysUserService,
                           SysMessageService sysMessageService) {
        this.discCaseMapper = discCaseMapper;
        this.discDecisionMapper = discDecisionMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    @Override
    @Transactional
    public Long createCase(DiscCaseCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // ① 身份闸：只有辅导员/书记/管理员能登记（学生没有 disc:case:add 权限点，
        //    Controller 注解是第一道闸，这里是第二道——权限注解可能被漏加，Service 必须自保）
        requireRole(userId, "counselor", "仅辅导员/书记可登记违纪事件");

        // ② 学生档案存在性（跨模块走接口；不存在返回 null，翻译成 404 业务话术）
        StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + dto.getStudentId());
        }

        // ③ 写路径数据权限：只能登记自己范围内的学生（踩坑 #22）
        assertStudentInScope(userId, student.getClassId());

        // ④ 业务规则：违纪发生时间不能晚于当前（"未来的违纪"不存在——防御式编程的常识校验）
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
        discCase.setStatus(0);   // 待处理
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
        if (discCase.getStatus() != null && discCase.getStatus() == 1) {
            throw new BusinessException("该事件已作出处分决定，不能重复处分");
        }

        // ② 写路径数据权限：只能处分自己范围内的学生
        StuStudent student = stuStudentService.findByIdAny(discCase.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + discCase.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId());

        // ③ 级别合法性：DTO 已限 1~5，这里再用枚举收编一次（多层防御，DiscLevel.of 抛异常=数据坏了）
        DiscLevel level = DiscLevel.of(dto.getDiscLevel());

        // ④ 同事务双写：插决定（初始=决定中）+ 事件置为已处分。
        //    @Transactional 保证"要么都有要么都没有"——这就是事务的原子性（第 9 课知识点再落地）。
        DiscDecision decision = new DiscDecision();
        decision.setCaseId(caseId);
        decision.setStudentId(discCase.getStudentId());
        decision.setDiscLevel(dto.getDiscLevel());
        decision.setDecisionNo(dto.getDecisionNo());
        decision.setDecisionDate(dto.getDecisionDate());
        decision.setValidPeriod(dto.getValidPeriod());
        decision.setStatus(DiscStatus.DRAFT.getCode());
        decision.setRemark(dto.getRemark());
        decision.setCreateTime(LocalDateTime.now());
        discDecisionMapper.insert(decision);
        discCaseMapper.updateStatus(caseId, 1);

        // ⑤ 消息通知学生（与业务同事务：回滚则消息不落库，不产生"假通知"——第 12 课知识点）
        sysMessageService.sendMessage(student.getUserId(),
                "违纪处分决定",
                "你因违纪被作出处分决定（" + level.getText() + "，文号：" + dto.getDecisionNo() + "），如有异议可按规定申诉。");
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
        // ② 子状态机：决定中 → 已生效（DiscStatus 转移表是唯一权威，非法流转直接 400）
        DiscStatus current = DiscStatus.of(decision.getStatus());
        if (!current.canTransitTo(DiscStatus.EFFECTIVE)) {
            throw new BusinessException("状态流转不合法: " + current.getText() + " -> " + DiscStatus.EFFECTIVE.getText());
        }
        // ③ 写路径数据权限
        StuStudent student = stuStudentService.findByIdAny(decision.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + decision.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId());

        // ④ 状态流转 + 消息通知
        discDecisionMapper.updateStatus(decisionId, DiscStatus.EFFECTIVE.getCode());
        sysMessageService.sendMessage(student.getUserId(),
                "处分已生效",
                "你的处分决定（" + DiscLevel.of(decision.getDiscLevel()).getText() + "，文号：" + decision.getDecisionNo() + "）已生效。");
    }

    @Override
    public PageResult<DiscCaseVO> page(DiscCaseQuery query) {
        // ① 数据权限第一版：把"当前角色能看哪些行"翻译成查询条件
        applyScope(query);
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());   // 辅导员没带班 → 空页（空范围 ≠ 全范围，踩坑 #22）
        }
        // ② 分页兜底 + 只查未删除 + 算偏移量（全项目统一口径，架构文档 9.2）
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setDeleted(0);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ③ 总数 + 当前页（XML 四表 JOIN 一次带全展示字段，避免 N+1）
        long total = discCaseMapper.findCountByQuery(query);
        List<DiscCaseVO> records = discCaseMapper.findByQuery(query);
        // ④ 编码 → 文案翻译（编码入库、文案出库）
        records.forEach(vo -> {
            if (vo.getDiscLevel() != null) {
                vo.setDiscLevelText(DiscLevel.of(vo.getDiscLevel()).getText());
            }
            if (vo.getDecisionStatus() != null) {
                vo.setDecisionStatusText(DiscStatus.of(vo.getDecisionStatus()).getText());
            }
        });
        return new PageResult<>(total, records);
    }

    // ===== 私有助手 =====

    /** 要求当前用户具备某角色（admin 恒放行——系统兜底），否则 403 */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains(roleCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /** 写路径数据范围复核：admin 全部 / 辅导员本班 / 书记本院（与请假模块 assertApproverScope 同构） */
    private void assertStudentInScope(Long userId, Long classId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("counselor")) {
            if (classId != null && eduClassService.findClassIdsByCounselorId(userId).contains(classId)) return;
        }
        if (roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && classId != null) {
                EduClassVO clazz = eduClassService.findById(classId);
                if (me.getCollegeId().equals(clazz.getCollegeId())) return;
            }
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该学生");
    }

    /** 查询数据范围：admin 不过滤 / 辅导员本班 / 书记本院 / 学生本人（无档案或空范围 = 空结果，绝不放行全部） */
    private void applyScope(DiscCaseQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("counselor")) {
            query.setClassIds(eduClassService.findClassIdsByCounselorId(userId));
            return;
        }
        if (roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        // student 角色（及一切其他角色）：只能看自己的事件——studentId = 登录人对应的档案 id
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }
}
