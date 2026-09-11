package com.kk.stumanager.modules.party.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.party.dto.PartyAdvanceCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.entity.PartyProcess;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.entity.PartyProfileType;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.mapper.PartyProcessMapper;
import com.kk.stumanager.modules.party.mapper.PartyProfileMapper;
import com.kk.stumanager.modules.party.service.PartyService;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 党团业务实现（第 17 课）。
 *
 * 【三个方法的套路】
 * createProfile：建档 = 插档案 + 插流程第1阶段行，@Transactional 双写（回滚则都不落）
 * advance      ：推进 = 完成当前行 + 插入下一阶段行（第5阶段完成联动档案=党员）
 * profilePage  ：数据权限 + 文案翻译（与其他模块分页同构）
 */
@Slf4j
@Service
public class PartyServiceImpl implements PartyService {

    // ===== 依赖注入 =====
    private final PartyProfileMapper partyProfileMapper;
    private final PartyProcessMapper partyProcessMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;

    public PartyServiceImpl(PartyProfileMapper partyProfileMapper,
                            PartyProcessMapper partyProcessMapper,
                            StuStudentService stuStudentService,
                            EduClassService eduClassService,
                            SysUserService sysUserService,
                            SysMessageService sysMessageService) {
        this.partyProfileMapper = partyProfileMapper;
        this.partyProcessMapper = partyProcessMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    // ============================================================
    // 方法 1：createProfile —— 建档（@Transactional 双写）
    // ============================================================
    @Override
    @Transactional
    public Long createProfile(PartyProfileCreate dto) {
        // ── ① 身份闸：辅导员/书记可建（dean 恒兜底）────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "仅辅导员/书记/院长可建档");

        // ── ② 人员类型分流（第 29 课整改 18）：学生档案 / 教师账号 ──────
        int personType = dto.getPersonType() == null ? 2 : dto.getPersonType();
        PartyProfile profile = new PartyProfile();
        profile.setPersonType(personType);
        if (personType == 1) {
            // 教师：必须选择账号（教师没有学生档案）
            if (dto.getUserId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "教师建档必须选择账号");
            }
            if (sysUserService.findById(dto.getUserId()) == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "账号不存在: id=" + dto.getUserId());
            }
            profile.setUserId(dto.getUserId());
        } else {
            // 学生：档案存在性 + 写路径数据权限
            if (dto.getStudentId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "学生建档必须选择学生");
            }
            StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
            if (student == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + dto.getStudentId());
            }
            assertStudentInScope(userId, student.getClassId());
            profile.setStudentId(dto.getStudentId());
        }

        // ── ③ 落档案（profileType 空 → 默认 3 团员）──────────────────
        profile.setProfileType(dto.getProfileType() == null ? PartyProfileType.LEAGUE.getCode() : dto.getProfileType());
        profile.setBranchName(dto.getBranchName());
        profile.setJoinDate(dto.getJoinDate());
        profile.setRemark(dto.getRemark());
        profile.setDeleted(0);
        profile.setCreateTime(LocalDateTime.now());

        // ── ④ 落档案：捕获唯一键冲突 → 业务话术 ─────────────────────
        // （uk_student/uk_user 唯一键兜底：并发双建档时数据库拦下，翻译成友好 400）
        try {
            partyProfileMapper.insert(profile);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("该人员已有党团档案");
        }

        // ── ⑤ 学生落流程起始阶段行（教师不进入入党流程，无阶段）──────
        // 第 29 课整改：建档时可选任意阶段（补录历史档案），不传默认"入党申请人"
        if (personType == 2) {
            PartyStage startStage = dto.getCurrentStage() == null
                    ? PartyStage.APPLICANT : PartyStage.of(dto.getCurrentStage());
            PartyProcess process = new PartyProcess();
            process.setStudentId(profile.getStudentId());
            process.setStage(startStage.getCode());
            process.setStageStatus(0);
            process.setEnterDate(LocalDate.now());
            process.setCreateTime(LocalDateTime.now());
            partyProcessMapper.insert(process);
        }
        return profile.getId();
    }

    // ============================================================
    // 方法 1.5：updateProfile / deleteProfile / deleteProfileHard（第 29 课整改 17）
    // ============================================================
    @Override
    @Transactional
    public void updateProfile(Long id, PartyProfileCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "仅辅导员/书记/院长可编辑档案");
        PartyProfile exist = partyProfileMapper.findByIdAny(id);
        if (exist == null || exist.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
        }
        // 数据范围复核：学生档案按班级，教师档案按学院
        if (exist.getStudentId() != null) {
            StuStudent student = stuStudentService.findByIdAny(exist.getStudentId());
            if (student != null) assertStudentInScope(userId, student.getClassId());
        } else {
            assertCollegeInScope(userId, exist.getUserId());
        }
        PartyProfile update = new PartyProfile();
        update.setId(id);
        update.setProfileType(dto.getProfileType() == null ? exist.getProfileType() : dto.getProfileType());
        update.setBranchName(dto.getBranchName());
        update.setJoinDate(dto.getJoinDate());
        update.setRemark(dto.getRemark());
        partyProfileMapper.update(update);
    }

    @Override
    @Transactional
    public void deleteProfile(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "仅辅导员/书记/院长可删除档案");
        PartyProfile exist = partyProfileMapper.findByIdAny(id);
        if (exist == null || exist.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
        }
        if (exist.getStudentId() != null) {
            StuStudent student = stuStudentService.findByIdAny(exist.getStudentId());
            if (student != null) assertStudentInScope(userId, student.getClassId());
        } else {
            assertCollegeInScope(userId, exist.getUserId());
        }
        partyProfileMapper.softDelete(id);
    }

    @Override
    @Transactional
    public void deleteProfileHard(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "彻底删除档案由院长操作");
        PartyProfile exist = partyProfileMapper.findByIdAny(id);
        if (exist == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
        }
        partyProfileMapper.hardDelete(id);
    }

    // ============================================================
    // 方法 2：advance —— 推进入党流程（本课最核心）
    // ============================================================
    @Override
    @Transactional
    public void advance(Long profileId, PartyAdvanceCreate dto) {
        // ── ① 身份闸：书记/院长 ────────────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "流程推进由书记/院长操作");

        // ── ② 档案存在性 + 数据权限 ──────────────────────────────────
        PartyProfile profile = partyProfileMapper.findByIdAny(profileId);
        if (profile == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
        }
        StuStudent student = stuStudentService.findByIdAny(profile.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + profile.getStudentId());
        }
        assertStudentInScope(userId, student.getClassId());

        // ── ③ 找"进行中"的阶段行；没有 → 流程未开始或已走完 ─────────
        PartyProcess current = partyProcessMapper.findCurrentByStudent(profile.getStudentId());
        if (current == null) {
            throw new BusinessException("没有进行中的阶段：流程未开始或已全部完成");
        }

        // ── ④ 完成当前行（回填完成日期/操作人/意见，状态置已完成）───
        // 第 36 课：updateComplete 带 stage_status=0 前置条件（CAS），影响行数 0 = 已被并发推进
        if (partyProcessMapper.updateComplete(current.getId(), LocalDate.now(), userId, dto.getOpinion()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该阶段已被推进，请刷新后重试");
        }

        // ── ⑤ 算下一阶段 ─────────────────────────────────────────────
        PartyStage next = PartyStage.of(current.getStage()).next();
        if (next == null) {
            // ⑤a 已是正式党员：联动档案身份改为党员(1) + 通知
            partyProfileMapper.updateType(profileId, PartyProfileType.MEMBER.getCode());
            sysMessageService.sendMessage(student.getUserId(), "入党流程完成",
                    "祝贺你正式成为中国共产党党员！");
            return;
        }
        // ⑤b 未走完：插入下一阶段"进行中"行 + 通知
        PartyProcess nextRow = new PartyProcess();
        nextRow.setStudentId(profile.getStudentId());
        nextRow.setStage(next.getCode());
        nextRow.setStageStatus(0);
        nextRow.setEnterDate(LocalDate.now());
        nextRow.setCreateTime(LocalDateTime.now());
        partyProcessMapper.insert(nextRow);
        sysMessageService.sendMessage(student.getUserId(), "入党流程推进",
                "你已进入第 " + next.getCode() + " 阶段：" + next.getText());
    }

    // ============================================================
    // 方法 3：profilePage —— 档案分页（与资助/违纪分页同构）
    // ============================================================
    @Override
    public PageResult<PartyProfileVO> profilePage(PartyProfileQuery query) {
        // ── ① 数据权限 ───────────────────────────────────────────────
        applyScope(query);

        // ── ② 空范围守卫（辅导员没带班 → 空页）─────────────────────
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }

        // ── ③ 分页兜底 + 偏移量 ──────────────────────────────────────
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        // ── ④ 总数 + 当前页（XML 已 JOIN 出 studentName/className/currentStage）─
        long total = partyProfileMapper.findCountByQuery(query);
        List<PartyProfileVO> records = partyProfileMapper.findByQuery(query);

        // ── ⑤ 文案翻译 ───────────────────────────────────────────────
        records.forEach(vo -> {
            vo.setProfileTypeText(PartyProfileType.of(vo.getProfileType()).getText());
            vo.setPersonTypeText(vo.getPersonType() != null && vo.getPersonType() == 1 ? "教师" : "学生");
            if (vo.getCurrentStage() != null) {
                vo.setCurrentStageText(PartyStage.of(vo.getCurrentStage()).getText());
            }
        });
        return new PageResult<>(total, records);
    }

    @Override
    public List<String> branchOptions() {
        // 支部下拉：取已存在支部名称去重（前端 el-select 允许输入新支部，故不是封闭字典）
        return partyProfileMapper.findDistinctBranches();
    }

    // ============================================================
    // 私有助手
    // ============================================================

    /** 角色闸：dean 恒放行（业务最高角色） */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean") && !roles.contains(roleCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    /** 多角色闸：dean 恒放行；命中任一角色即放行（建档用：辅导员或书记） */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;   // admin = 系统最高权限
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /** 写路径数据范围复核：dean/书记本院 / 辅导员本班（dean 功能上兜底放行，数据同样以本院为界） */
    private void assertStudentInScope(Long userId, Long classId) {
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
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该学生");
    }

    /** 教师档案的数据范围复核：admin 全量；dean/书记仅本院教师（第 29 课整改 18） */
    private void assertCollegeInScope(Long userId, Long personUserId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            SysUser person = sysUserService.findById(personUserId);
            if (me.getCollegeId() != null && person != null
                    && me.getCollegeId().equals(person.getCollegeId())) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该教师档案");
    }

    /** 读路径数据范围：dean/书记本院 / 辅导员本班 / 学生本人 */
    private void applyScope(PartyProfileQuery query) {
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
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * 【踩坑 #22 的"空范围 = 全范围"】XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 第 36 课：实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }
}
