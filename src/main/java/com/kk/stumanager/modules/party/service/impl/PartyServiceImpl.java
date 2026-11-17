package com.kk.stumanager.modules.party.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.file.config.FileStorageProperties;
import com.kk.stumanager.modules.party.dto.PartyApplyCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialAuditCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialUpdate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.entity.MaterialAuditStatus;
import com.kk.stumanager.modules.party.entity.PartyDevMaterial;
import com.kk.stumanager.modules.party.entity.PartyDevStep;
import com.kk.stumanager.modules.party.entity.PartyDerivedIdentity;
import com.kk.stumanager.modules.party.entity.PartyProcess;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.entity.PartyProfileType;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.entity.PartyStageStatus;
import com.kk.stumanager.modules.party.mapper.PartyDevMaterialMapper;
import com.kk.stumanager.modules.party.mapper.PartyDevStepMapper;
import com.kk.stumanager.modules.party.mapper.PartyProcessMapper;
import com.kk.stumanager.modules.party.mapper.PartyProfileMapper;
import com.kk.stumanager.modules.party.service.PartyService;
import com.kk.stumanager.modules.party.vo.PartyDevelopDetailVO;
import com.kk.stumanager.modules.party.vo.PartyDevelopStageVO;
import com.kk.stumanager.modules.party.vo.PartyDevelopStepVO;
import com.kk.stumanager.modules.party.vo.PartyMaterialVO;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;
import com.kk.stumanager.modules.party.vo.PartyStepDictVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMenuService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 党团业务实现（党团发展流程改造）。
 *
 * 【这一课的三个核心套路】
 * ① 身份推导不落库：profile_type 只标"走不走入党流程"，真实身份（积极分子/预备党员…）
 *    由流程行推导（deriveIdentity）——两个维度从此单一事实源，根治"阶段与身份各写各的"；
 * ② 材料审核制：学生按 39 步字典传图 → submitStage CAS 0→1 → 教师逐条 audit →
 *    advance 要求"必答步骤每张材料全过审" CAS 1→2 开下一阶段；打回联动 1→0；
 * ③ 写路径防探测：档案不存在/软删/跨院一律同一句 404，不给探测者"存在但无权"的信号。
 *
 * 【实现 InitializingBean】afterPropertiesSet 跑存量 stage_status 归一（幂等 UPDATE），
 * 不用 CommandLineRunner 是因为 @SpringBootTest 不保证触发 Runner，而 Bean 初始化一定执行。
 */
@Slf4j
@Service
public class PartyServiceImpl implements PartyService, InitializingBean {

    /** 递交入党申请书固定登记的步骤 ID（lesson49 种子：101=阶段1 第1步「入党申请书」，显式 id 全局稳定） */
    private static final int APPLY_STEP_ID = 101;

    /** 每个步骤最多 9 张图片（与前端上传组件上限一致） */
    private static final int MAX_MATERIALS_PER_STEP = 9;

    /** 教师侧判定权限点：有"材料审核"权限 = 可跨阶段代传/改/删、可审材料、可代提交 */
    private static final String PERM_MATERIAL_AUDIT = "party:material:audit";

    /** 本地模式回显地址前缀（dev=/api-dev、prod=/api 两个 context-path 都放行，见 docs ） */
    private static final String LOCAL_VIEW_PREFIX_DEV = "/api-dev/file/view/";
    private static final String LOCAL_VIEW_PREFIX_PROD = "/api/file/view/";

    /** 缺项清单连接符：400 消息口径「材料未齐全：谈话、入党申请人公示」，前端原样透出 */
    private static final String MISS_JOINER = "、";

    // ===== 依赖注入 =====
    private final PartyProfileMapper partyProfileMapper;
    private final PartyProcessMapper partyProcessMapper;
    private final PartyDevStepMapper partyDevStepMapper;
    private final PartyDevMaterialMapper partyDevMaterialMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final EduCollegeService eduCollegeService;
    private final SysUserService sysUserService;
    private final SysMenuService sysMenuService;
    private final SysMessageService sysMessageService;
    private final FileStorageProperties fileStorageProperties;

    public PartyServiceImpl(PartyProfileMapper partyProfileMapper,
                            PartyProcessMapper partyProcessMapper,
                            PartyDevStepMapper partyDevStepMapper,
                            PartyDevMaterialMapper partyDevMaterialMapper,
                            StuStudentService stuStudentService,
                            EduClassService eduClassService,
                            EduCollegeService eduCollegeService,
                            SysUserService sysUserService,
                            SysMenuService sysMenuService,
                            SysMessageService sysMessageService,
                            FileStorageProperties fileStorageProperties) {
        this.partyProfileMapper = partyProfileMapper;
        this.partyProcessMapper = partyProcessMapper;
        this.partyDevStepMapper = partyDevStepMapper;
        this.partyDevMaterialMapper = partyDevMaterialMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.eduCollegeService = eduCollegeService;
        this.sysUserService = sysUserService;
        this.sysMenuService = sysMenuService;
        this.sysMessageService = sysMessageService;
        this.fileStorageProperties = fileStorageProperties;
    }

    // ============================================================
    // 存量语义归一：旧 stage_status=1 且带完成日期 = 旧"已完成" → 新 2（已通过已推进）
    // ============================================================
    @Override
    public void afterPropertiesSet() {
        // 【为什么要归一】stage_status 语义从 0/1 两态扩为 0/1/2 三态，1 的含义从"已完成"变成"待审"。
        // 旧写入的"已完成"必带 complete_date，与新的"待审（没完成日期）"天然可分 → 条件 UPDATE 幂等：
        // 迁移过的行 status=2 不再命中，重复启动零副作用。主线程已把 complete_date IS NULL 的 1 归回 0，
        // 这里补上另一半（complete_date 非空的 1 → 2）。
        int migrated = partyProcessMapper.migrateLegacyCompleted();
        if (migrated > 0) {
            log.info("党团流程存量 stage_status 归一：{} 行旧『已完成(1)』已迁移为『已通过已推进(2)』", migrated);
        }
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

        // ── ② 档案类型闸：下线团员档案，只剩 1入党流程 ─────────
        int profileType = dto.getProfileType() == null ? PartyProfileType.MEMBER.getCode() : dto.getProfileType();
        requireSelectableProfileType(profileType);

        // ── ③ 人员类型分流（整改 18）：学生档案 / 教师账号 ──────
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

        // ── ④ 同类型判重 + 软删旧行探测（F2/M-09 复活式重建的前置）────────
        // 一个学生允许"团员档案 + 入党流程档案"并存，判重必须按 (studentId, profileType) 口径，
        // 不能再按"学生有没有档案"——否则有团员档案的学生永远建不了入党档案。
        // F2/M-09：这里查"不限删除状态"：命中未删 → 400；
        // 命中软删 → ⑤ 走复活岔路复用旧行 id（保留旧档案的发展材料）。
        PartyProfile anyProfile = personType == 2
                ? partyProfileMapper.findByStudentAndTypeAny(dto.getStudentId(), profileType) : null;
        if (anyProfile != null && anyProfile.getDeleted() == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该学生已有" + PartyProfileType.textOf(profileType) + "档案");
        }

        profile.setProfileType(profileType);
        // 教师没有 student_id，无法走 party_process；起始阶段直接落在档案上。
        // 学生仍以 party_process 为唯一事实源，档案上的 current_stage 保持 null。
        if (personType == 1 && profileType == PartyProfileType.MEMBER.getCode()) {
            int teacherStage = dto.getCurrentStage() == null
                    ? PartyStage.APPLICANT.getCode() : dto.getCurrentStage();
            PartyStage.of(teacherStage);   // 非法阶段码防御
            profile.setCurrentStage(teacherStage);
        }
        profile.setBranchName(dto.getBranchName());
        profile.setJoinDate(dto.getJoinDate());
        profile.setRemark(dto.getRemark());
        profile.setDeleted(0);
        profile.setCreateTime(LocalDateTime.now());

        // ── ⑤ 落档案：软删旧行复活复用其 id，其余 insert；唯一键冲突兜底为业务话术 ──
        if (anyProfile != null) {
            // 复用旧行 id：uk_student_type(student_id, profile_type) 不含 deleted，insert 必撞键
            profile.setId(anyProfile.getId());
            partyProfileMapper.restore(anyProfile.getId(), personType, dto.getBranchName(), dto.getRemark());
        } else {
            try {
                partyProfileMapper.insert(profile);
            } catch (DuplicateKeyException e) {
                // 并发双建档：数据库拦下后重查一次——命中的若是软删旧行同样复活复用
                PartyProfile race = personType == 2
                        ? partyProfileMapper.findByStudentAndTypeAny(dto.getStudentId(), profileType) : null;
                if (race == null || race.getDeleted() == 0) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            (personType == 1 ? "该教师已有" : "该学生已有") + PartyProfileType.textOf(profileType) + "档案");
                }
                profile.setId(race.getId());
                partyProfileMapper.restore(race.getId(), personType, dto.getBranchName(), dto.getRemark());
            }
        }

        // ── ⑥ 学生入党流程档案：同事务开起始阶段行；团员档案无流程行 ────
        // 教师本人档案（personType=1）没有 studentId，不进入党流程。
        // 补录场景：currentStage 可指定 1~6；=6 表示"直接录为正式党员"，终态不开行（推导即正式党员）。
        if (personType == 2 && profileType == PartyProfileType.MEMBER.getCode()) {
            int startStage = dto.getCurrentStage() == null ? PartyStage.APPLICANT.getCode() : dto.getCurrentStage();
            PartyStage.of(startStage);   // 非法阶段码在这里被防御式拦下（@Max 之外的双保险）
            if (startStage < PartyStage.FULL_MEMBER.getCode()) {
                PartyProcess process = new PartyProcess();
                process.setStudentId(profile.getStudentId());
                process.setStage(startStage);
                process.setStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
                process.setEnterDate(LocalDate.now());
                process.setCreateTime(LocalDateTime.now());
                partyProcessMapper.insert(process);
            }
            syncStudentPoliticalStatus(profile.getStudentId(), startStage);
        }
        return profile.getId();
    }

    @Override
    public void requireCreateRole() {
        requireAnyRole(StpUtil.getLoginIdAsLong(), List.of("counselor", "secretary"), "仅辅导员/书记/院长可建档");
    }

    @Override
    public void assertCreateScope(int personType, Long classId, Long personUserId) {
        Long userId = StpUtil.getLoginIdAsLong();
        if (personType == 1) {
            assertCollegeInScope(userId, personUserId);
        } else {
            assertStudentInScope(userId, classId);
        }
    }

    // ============================================================
    // 方法 1.5：updateProfile / deleteProfile / deleteProfileHard（整改 17，类型闸）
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
        // M-26 数据范围复核：学生档案按班级，教师档案按学院；跨院/越界一律与"档案不存在"逐字一致的
        // 404（与 requireDevelopProfile 同口径，不给探测者"存在但无权"的信号）。角色不足仍由上面的
        // requireAnyRole 抛 403，不在这里降级。
        if (exist.getStudentId() != null) {
            StuStudent student = stuStudentService.findByIdAny(exist.getStudentId());
            if (student == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
            }
            try {
                assertStudentInScope(userId, student.getClassId());
            } catch (BusinessException e) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
            }
        } else {
            try {
                assertCollegeInScope(userId, exist.getUserId());
            } catch (BusinessException e) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
            }
        }
        int profileType = dto.getProfileType() == null ? exist.getProfileType() : dto.getProfileType();
        requireSelectableProfileType(profileType);
        // 类型切换撞 uk_student_type 的前置翻译：学生改 3→1 而入党流程档案已存在 → 400（不让裸 DuplicateKey 冒 500）
        if (exist.getStudentId() != null && !Integer.valueOf(profileType).equals(exist.getProfileType())
                && partyProfileMapper.findByStudentAndType(exist.getStudentId(), profileType) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该学生已有" + PartyProfileType.textOf(profileType) + "档案");
        }

        PartyProfile update = new PartyProfile();
        update.setId(id);
        update.setProfileType(profileType);
        update.setBranchName(dto.getBranchName());
        update.setJoinDate(dto.getJoinDate());
        update.setRemark(dto.getRemark());
        partyProfileMapper.update(update);

        // 团员档案被改成入党流程档案：补开阶段1流程行（否则出现"有档案无流程"的半初始化态）。
        // 反向改（1→3）不动流程行：party_process 是审计数据，留着不改身份推导（type=3 恒推导团员）。
        if (exist.getStudentId() != null
                && !Integer.valueOf(PartyProfileType.MEMBER.getCode()).equals(exist.getProfileType())
                && profileType == PartyProfileType.MEMBER.getCode()) {
            insertStageRowIfAbsent(exist.getStudentId(), PartyStage.APPLICANT.getCode());
        }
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
        // M-26：跨院/越界与"档案不存在"同 404 同文案（防探测）；角色不足仍由 requireAnyRole 抛 403
        if (exist.getStudentId() != null) {
            StuStudent student = stuStudentService.findByIdAny(exist.getStudentId());
            if (student == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
            }
            try {
                assertStudentInScope(userId, student.getClassId());
            } catch (BusinessException e) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
            }
        } else {
            try {
                assertCollegeInScope(userId, exist.getUserId());
            } catch (BusinessException e) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + id);
            }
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
    // 方法 2：apply —— 递交入党申请书（建档 + 阶段1行 + 申请书材料三步一体）
    // ============================================================
    @Override
    @Transactional
    public Long apply(PartyApplyCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生本人可递交入党申请书");
        }

        // 判重按 (studentId, profileType=1) 口径：团员档案不挡入党申请（双档案并存）。
        // 活跃唯一键已不让软删行占位；这里仍查"不限删除状态"是为了重新申请时复活旧档案、
        // 复用其 id 继续挂新流程行/材料——历史记录不丢，也不会散落多份软删档案。
        PartyProfile anyProfile = partyProfileMapper.findByStudentAndTypeAny(
                student.getId(), PartyProfileType.MEMBER.getCode());
        if (anyProfile != null && anyProfile.getDeleted() == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已提交过入党申请");
        }
        guardImageUrl(dto.getImageUrl());
        PartyDevStep applyStep = requireStep(APPLY_STEP_ID);

        PartyProfile profile = new PartyProfile();
        profile.setPersonType(2);
        profile.setStudentId(student.getId());
        profile.setProfileType(PartyProfileType.MEMBER.getCode());
        profile.setDeleted(0);
        profile.setCreateTime(LocalDateTime.now());
        if (anyProfile != null) {
            // 复活软删旧档案：复用 id，新流程行/新申请书继续挂同一档案
            profile.setId(anyProfile.getId());
            partyProfileMapper.restore(anyProfile.getId(), 2, null, null);
        } else {
            try {
                partyProfileMapper.insert(profile);
            } catch (DuplicateKeyException e) {
                // 并发双击"递交"：重查一次，命中的若是软删旧行同样复活复用；否则话术与前置判重一致
                PartyProfile race = partyProfileMapper.findByStudentAndTypeAny(
                        student.getId(), PartyProfileType.MEMBER.getCode());
                if (race == null || race.getDeleted() == 0) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "已提交过入党申请");
                }
                profile.setId(race.getId());
                partyProfileMapper.restore(race.getId(), 2, null, null);
            }
        }

        PartyProcess first = new PartyProcess();
        first.setStudentId(student.getId());
        first.setStage(PartyStage.APPLICANT.getCode());
        first.setStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
        first.setEnterDate(LocalDate.now());
        first.setCreateTime(LocalDateTime.now());
        partyProcessMapper.insert(first);

        // 申请书即第一份材料：审核态待审、上传人=本人，流程从"缺 102/103"的进行中起步
        PartyDevMaterial material = new PartyDevMaterial();
        material.setProfileId(profile.getId());
        material.setStepId(applyStep.getId());
        material.setStepName(applyStep.getStepName());
        material.setTitle(StringUtils.hasText(dto.getTitle()) ? dto.getTitle().trim() : applyStep.getStepName());
        material.setImageUrl(dto.getImageUrl().trim());
        material.setAuditStatus(MaterialAuditStatus.PENDING.getCode());
        material.setUploaderId(userId);
        material.setDeleted(0);
        material.setCreateTime(LocalDateTime.now());
        partyDevMaterialMapper.insert(material);
        return profile.getId();
    }

    // ============================================================
    // 方法 3：stepList / developDetail / myDevelop —— 只读三件套
    // ============================================================
    @Override
    public List<PartyStepDictVO> stepList() {
        return partyDevStepMapper.findAllNotDeleted().stream().map(step -> {
            PartyStepDictVO vo = new PartyStepDictVO();
            vo.setId(step.getId());
            vo.setStage(step.getStage());
            vo.setStepName(step.getStepName());
            vo.setRequired(step.getRequired());
            vo.setTimeHint(step.getTimeHint());
            vo.setSortOrder(step.getSortOrder());
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public PartyDevelopDetailVO developDetail(Long profileId) {
        // develop 详情统一按"入党流程档案"暴露：非 1 类档案（团员/废止 2）按防探测口径 404
        PartyProfile profile = requireDevelopProfile(profileId, StpUtil.getLoginIdAsLong());
        return buildDevelopDetail(profile);
    }

    @Override
    public PartyDevelopDetailVO myDevelop() {
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            return null;
        }
        PartyProfile profile = partyProfileMapper.findByStudentAndType(
                student.getId(), PartyProfileType.MEMBER.getCode());
        // 无入党流程档案 → data=null（不是 404）：前端据此显示"递交入党申请书"入口
        return profile == null ? null : buildDevelopDetail(profile);
    }

    /** 组装发展详情：五阶段全量矩阵 + 推导身份 + 停留阶段状态（教师/学生两端共用一个装配口） */
    private PartyDevelopDetailVO buildDevelopDetail(PartyProfile profile) {
        StuStudent student = profile.getStudentId() == null
                ? null : stuStudentService.findByIdAny(profile.getStudentId());
        if (profile.getStudentId() != null && student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profile.getId());
        }
        SysUser teacher = student == null ? sysUserService.findById(profile.getUserId()) : null;
        if (student == null && teacher == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profile.getId());
        }
        PartyDevelopDetailVO vo = new PartyDevelopDetailVO();
        vo.setProfileId(profile.getId());
        vo.setStudentName(student != null ? student.getName() : teacher.getRealName());
        vo.setStudentNo(student != null ? userNoOf(student.getUserId()) : teacher.getUserNo());
        vo.setCollegeName(student != null
                ? collegeNameOf(student.getClassId()) : collegeNameOfCollege(teacher.getCollegeId()));

        List<PartyDevStep> steps = partyDevStepMapper.findAllNotDeleted();
        List<PartyProcess> rows = student == null ? List.of() : partyProcessMapper.findByStudent(student.getId());
        PartyProcess current = latestActiveRow(rows);
        PartyDerivedIdentity identity;
        if (student == null) {
            // 教师档案没有 party_process：阶段来自 party_profile.current_stage。
            int teacherStage = profile.getCurrentStage() == null
                    ? PartyStage.FULL_MEMBER.getCode() : profile.getCurrentStage();
            identity = PartyDerivedIdentity.fromStage(teacherStage);
            vo.setCurrentStage(teacherStage);
            vo.setCurrentStageText(PartyStage.textOf(teacherStage));
            if (teacherStage < PartyStage.FULL_MEMBER.getCode()) {
                vo.setCurrentStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
            }
        } else {
            identity = deriveIdentity(rows, current);
            if (current != null) {
                vo.setCurrentStage(current.getStage());
                vo.setCurrentStageText(PartyStage.textOf(current.getStage()));
                vo.setCurrentStageStatus(current.getStageStatus());
            } else if (!rows.isEmpty()) {
                // 全部推进完成（或存量终态行已不可见）：当前阶段收口在 6=正式党员，无停留行故状态 null
                vo.setCurrentStage(PartyStage.FULL_MEMBER.getCode());
                vo.setCurrentStageText(PartyStage.FULL_MEMBER.getText());
            }
        }
        vo.setDerivedIdentityText(identity.getText());
        vo.setFinished(identity == PartyDerivedIdentity.FULL_MEMBER);

        // 材料按步骤归组（未到阶段的"历史纠正"材料照常带出）
        Map<Integer, List<PartyMaterialVO>> matsByStep = partyDevMaterialMapper
                .findVOsByProfile(profile.getId()).stream()
                .peek(m -> m.setAuditStatusText(MaterialAuditStatus.textOf(m.getAuditStatus())))
                .collect(Collectors.groupingBy(PartyMaterialVO::getStepId));

        List<PartyDevelopStageVO> stages = new ArrayList<>();
        for (int stage = PartyStage.APPLICANT.getCode(); stage <= PartyStage.PROBATION_EDUCATION.getCode(); stage++) {
            // for 变量非 effectively final，lambda 捕获前先拷贝
            final int stageNo = stage;
            PartyDevelopStageVO stageVO = new PartyDevelopStageVO();
            stageVO.setStage(stage);
            stageVO.setStageText(PartyStage.textOf(stage));
            Integer stageStatus = rows.stream().filter(r -> r.getStage() == stageNo)
                    .map(PartyProcess::getStageStatus).reduce((a, b) -> b).orElse(null);
            // 教师没有流程行：当前阶段之前=已通过，当前阶段=进行中；终态则五个阶段全部=已通过
            if (student == null && vo.getCurrentStage() != null) {
                if (vo.isFinished() || stageNo < vo.getCurrentStage()) {
                    stageStatus = PartyStageStatus.ADVANCED.getCode();
                } else if (stageNo == vo.getCurrentStage()) {
                    stageStatus = PartyStageStatus.IN_PROGRESS.getCode();
                }
            }
            stageVO.setStatus(stageStatus);
            List<PartyDevelopStepVO> stepVOs = new ArrayList<>();
            for (PartyDevStep step : steps) {
                if (step.getStage() != stageNo) {
                    continue;
                }
                PartyDevelopStepVO stepVO = new PartyDevelopStepVO();
                stepVO.setStepId(step.getId());
                stepVO.setStepName(step.getStepName());
                stepVO.setRequired(step.getRequired());
                stepVO.setTimeHint(step.getTimeHint());
                stepVO.setMaterials(matsByStep.getOrDefault(step.getId(), List.of()));
                stepVOs.add(stepVO);
            }
            stageVO.setSteps(stepVOs);
            stages.add(stageVO);
        }
        vo.setStages(stages);
        return vo;
    }

    // ============================================================
    // 方法 4：submitStage —— 提交阶段审核（学生点"提交审核"，教师可代提交）
    // ============================================================
    @Override
    @Transactional
    public void submitStage(Long profileId) {
        Long userId = StpUtil.getLoginIdAsLong();
        PartyProfile profile = requireDevelopProfile(profileId, userId);
        StuStudent student = requireStudentOf(profile);

        PartyProcess current = partyProcessMapper.findCurrentByStudent(student.getId());
        if (current == null || current.getStage() >= PartyStage.FULL_MEMBER.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有进行中的阶段：流程未开始或已全部完成");
        }
        if (PartyStageStatus.of(current.getStageStatus()) == PartyStageStatus.SUBMITTED) {
            // 停留行只可能是 0/1 两态（findCurrentByStudent 的 IN(0,1)），非 0 即"已提交待审"
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前阶段已提交，等待审核");
        }

        // 进门闸前置：本阶段"计入必答"的每个步骤各 ≥1 张未删材料（可选步骤不查、群众跳过仅团员步骤）
        List<PartyDevStep> steps = partyDevStepMapper.findAllNotDeleted();
        Set<Integer> uploadedStepIds = partyDevMaterialMapper
                .findActiveByProfileIds(List.of(profile.getId())).stream()
                .map(PartyDevMaterial::getStepId).collect(Collectors.toSet());
        List<String> missing = steps.stream()
                .filter(s -> s.getStage().equals(current.getStage()) && countsAsRequiredBase(s))
                .filter(s -> !uploadedStepIds.contains(s.getId()))
                .map(PartyDevStep::getStepName).collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "材料未齐全：" + String.join(MISS_JOINER, missing));
        }

        // CAS 0→1：双击/并发提交时第二次影响行数 0 → 400，阶段不会被连提两次
        if (partyProcessMapper.updateSubmit(current.getId()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前阶段状态已变化，请刷新后重试");
        }
    }

    // ============================================================
    // 方法 5：advance —— 推进入党流程（书记/院长；教师角色不变；无请求体，阶段意见列留审计 NULL）
    // ============================================================
    @Override
    @Transactional
    public void advance(Long profileId) {
        // ── ① 身份闸：书记/院长 ────────────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "secretary", "流程推进由书记/院长操作");

        // ── ② 档案（跨院防探测 404）+ 停留行 ─────────────────────────
        PartyProfile profile = partyProfileMapper.findByIdAny(profileId);
        if (profile == null || profile.getDeleted() == 1
                || !Integer.valueOf(PartyProfileType.MEMBER.getCode()).equals(profile.getProfileType())
                || profile.getStudentId() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
        }
        StuStudent student = requireStudentOf(profile);
        if (!isAdminNow(userId)) {
            try {
                assertStudentInScope(userId, student.getClassId());
            } catch (BusinessException e) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
            }
        }

        PartyProcess current = partyProcessMapper.findCurrentByStudent(student.getId());
        if (current == null || current.getStage() >= PartyStage.FULL_MEMBER.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有进行中的阶段：流程未开始或已全部完成");
        }
        if (PartyStageStatus.of(current.getStageStatus()) == PartyStageStatus.IN_PROGRESS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前阶段尚未提交审核，不能推进");
        }

        // ── ③ 推进闸：必答步骤的每张已上传材料全部过审（可选步骤材料未审不挡推进）──
        List<PartyDevStep> steps = partyDevStepMapper.findAllNotDeleted();
        List<PartyDevMaterial> materials = partyDevMaterialMapper.findActiveByProfileIds(List.of(profile.getId()));
        List<String> notPassed = steps.stream()
                .filter(s -> s.getStage().equals(current.getStage()) && countsAsRequiredBase(s))
                .filter(s -> {
                    List<PartyDevMaterial> ofStep = materials.stream()
                            .filter(m -> m.getStepId().equals(s.getId())).collect(Collectors.toList());
                    // 一张都没传 或 存在未过审材料 → 挡推进
                    return ofStep.isEmpty() || ofStep.stream()
                            .anyMatch(m -> !Integer.valueOf(MaterialAuditStatus.PASSED.getCode()).equals(m.getAuditStatus()));
                })
                .map(PartyDevStep::getStepName).collect(Collectors.toList());
        if (!notPassed.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "以下材料未审核通过：" + String.join(MISS_JOINER, notPassed));
        }

        // ── ④ CAS 1→2 完成当前行（回填完成日期/操作人）─────────────────
        if (partyProcessMapper.updateAdvance(current.getId(), LocalDate.now(), userId, null) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该阶段已被推进，请刷新后重试");
        }

        // ── ⑤ 开下一阶段行；阶段5推完即毕业（不再开 6 行，推导 finished=正式党员）──
        PartyStage next = PartyStage.of(current.getStage()).next();
        if (next == null || next == PartyStage.FULL_MEMBER) {
            syncStudentPoliticalStatus(student.getId(), PartyStage.FULL_MEMBER.getCode());
            sysMessageService.sendMessage(student.getUserId(), "入党流程完成",
                    "祝贺你按期转正，正式成为中国共产党党员！");
            return;
        }
        PartyProcess nextRow = new PartyProcess();
        nextRow.setStudentId(student.getId());
        nextRow.setStage(next.getCode());
        nextRow.setStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
        nextRow.setEnterDate(LocalDate.now());
        nextRow.setCreateTime(LocalDateTime.now());
        partyProcessMapper.insert(nextRow);
        syncStudentPoliticalStatus(student.getId(), next.getCode());
        sysMessageService.sendMessage(student.getUserId(), "入党流程推进",
                "你已进入第 " + next.getCode() + " 阶段：" + next.getText());
    }

    /** 阶段4仍在接收审批中；只有进入5才成为预备党员，5完成才成为正式党员。 */
    private void syncStudentPoliticalStatus(Long studentId, int stage) {
        if (stage >= PartyStage.FULL_MEMBER.getCode()) {
            stuStudentService.syncPartyPoliticalStatus(studentId, true);
        } else if (stage >= PartyStage.PROBATION_EDUCATION.getCode()) {
            stuStudentService.syncPartyPoliticalStatus(studentId, false);
        }
        // 申请/积极分子/发展对象并不改变政治面貌，群众和共青团员保持原值。
    }

    // ============================================================
    // 方法 6：材料 add / edit / delete / audit（上传保护四闸 + 角色权限闸）
    // ============================================================
    @Override
    @Transactional
    public Long addMaterial(PartyMaterialCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PartyDevStep step = requireStep(dto.getStepId());
        PartyProfile profile = requireDevelopProfile(dto.getProfileId(), userId);
        StuStudent student = profile.getStudentId() == null ? null : requireStudentOf(profile);
        boolean teacher = isTeacherActor(userId);

        if (profile.getStudentId() == null) {
            // 教师本人档案：按 current_stage 开放当前阶段及以前的历史补传
            assertTeacherStageAllowed(profile, step.getStage(), "当前阶段不包含该步骤，不能上传");
        } else if (!teacher) {
            // 学生：可补传当前阶段及以前（中间/终态补录），不能传未来阶段；当前阶段待审时冻结当前阶段
            PartyProcess current = partyProcessMapper.findCurrentByStudent(student.getId());
            assertStudentStageAllowed(current, step.getStage(), "当前阶段不包含该步骤，不能上传");
        }
        String imageUrl = guardImageUrl(dto.getImageUrl());
        if (partyDevMaterialMapper.existsActiveByStepUrl(
                profile.getId(), step.getId(), imageUrl, null) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该图片已上传，请勿重复");
        }
        if (partyDevMaterialMapper.countActiveByProfileStep(profile.getId(), step.getId())
                >= MAX_MATERIALS_PER_STEP) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "每个步骤最多上传 " + MAX_MATERIALS_PER_STEP + " 张图片");
        }

        PartyDevMaterial material = new PartyDevMaterial();
        material.setProfileId(profile.getId());
        material.setStepId(step.getId());
        material.setStepName(step.getStepName());     // 名称快照：字典改名不篡改历史材料
        material.setTitle(StringUtils.hasText(dto.getTitle()) ? dto.getTitle().trim() : step.getStepName());
        material.setImageUrl(imageUrl);
        material.setAuditStatus(MaterialAuditStatus.PENDING.getCode());
        material.setUploaderId(userId);
        material.setDeleted(0);
        material.setCreateTime(LocalDateTime.now());
        partyDevMaterialMapper.insert(material);
        return material.getId();
    }

    @Override
    @Transactional
    public void updateMaterial(Long id, PartyMaterialUpdate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        boolean hasChange = StringUtils.hasText(dto.getImageUrl()) || StringUtils.hasText(dto.getTitle());
        if (!hasChange) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有需要修改的内容");
        }
        PartyDevMaterial material = requireActiveMaterial(id);
        PartyProfile profile = requireDevelopProfile(material.getProfileId(), userId);
        StuStudent student = profile.getStudentId() == null ? null : requireStudentOf(profile);
        boolean teacher = isTeacherActor(userId);

        String imageUrl = null;
        if (StringUtils.hasText(dto.getImageUrl())) {
            imageUrl = guardImageUrl(dto.getImageUrl());
            if (partyDevMaterialMapper.existsActiveByStepUrl(
                    profile.getId(), material.getStepId(), imageUrl, id) > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该图片已上传，请勿重复");
            }
        }
        if (profile.getStudentId() == null) {
            PartyDevStep step = requireStep(material.getStepId());
            assertTeacherStageAllowed(profile, step.getStage(), "当前阶段不包含该步骤，不能修改");
        } else if (!teacher) {
            // 学生改材料：限当前及以前阶段；已过审先锁（比"整阶段已提交"更具体，报错要指到材料上）
            PartyDevStep step = requireStep(material.getStepId());
            if (Integer.valueOf(MaterialAuditStatus.PASSED.getCode()).equals(material.getAuditStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "已通过审核的材料不能修改，请联系老师");
            }
            PartyProcess current = partyProcessMapper.findCurrentByStudent(student.getId());
            assertStudentStageAllowed(current, step.getStage(), "当前阶段不包含该步骤，不能修改");
        }
        // 换图在 XML 里同步重置审核态：旧图意见对新图无效，教师需重新过目。
        // M-07：学生路径附 audit_status<>1 守卫并校验影响行数——堵住"读到未审→教师刚好审过→学生换图"
        // 的 TOCTOU，避免静默撤销教师通过；教师（审核权限持有者）不加守卫，历史纠正仍可改已过审材料。
        int changed = partyDevMaterialMapper.updateContent(id, imageUrl,
                StringUtils.hasText(dto.getTitle()) ? dto.getTitle().trim() : null, !teacher);
        if (!teacher && changed == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已通过审核的材料不能修改");
        }
    }

    @Override
    @Transactional
    public void deleteMaterial(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        PartyDevMaterial material = requireActiveMaterial(id);
        PartyProfile profile = requireDevelopProfile(material.getProfileId(), userId);
        StuStudent student = profile.getStudentId() == null ? null : requireStudentOf(profile);

        if (profile.getStudentId() == null) {
            PartyDevStep step = requireStep(material.getStepId());
            assertTeacherStageAllowed(profile, step.getStage(), "当前阶段不包含该步骤，不能删除");
        } else if (!isTeacherActor(userId)) {
            // 同编辑口径：已过审材料先锁，再过阶段/提交态闸
            PartyDevStep step = requireStep(material.getStepId());
            if (Integer.valueOf(MaterialAuditStatus.PASSED.getCode()).equals(material.getAuditStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "已通过审核的材料不能删除，请联系老师");
            }
            PartyProcess current = partyProcessMapper.findCurrentByStudent(student.getId());
            assertStudentStageAllowed(current, step.getStage(), "当前阶段不包含该步骤，不能删除");
        }
        partyDevMaterialMapper.softDelete(id);
    }

    @Override
    @Transactional
    public void auditMaterial(Long id, PartyMaterialAuditCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // 审核权是教师侧判定本身：无 party:material:audit 权限点的人（学生）永远进不来
        if (!isTeacherActor(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅拥有材料审核权限的教师可审核");
        }
        if (!dto.getPass() && !StringUtils.hasText(dto.getOpinion())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "打回时必须填写审核意见");
        }
        PartyDevMaterial material = requireActiveMaterial(id);
        PartyProfile profile = requireDevelopProfile(material.getProfileId(), userId);
        StuStudent student = profile.getStudentId() == null ? null : requireStudentOf(profile);

        int auditStatus = dto.getPass() ? MaterialAuditStatus.PASSED.getCode() : MaterialAuditStatus.REJECTED.getCode();
        // H-07 版本 CAS：以"读到的 image_url"为期望值——教师审读期间学生换图则 0 行，直接 400，
        // 绝不把审核意见写进学生刚换上的新图（杜绝"审的是旧图、通过的却是新图"）。
        if (partyDevMaterialMapper.updateAudit(id, auditStatus,
                StringUtils.hasText(dto.getOpinion()) ? dto.getOpinion().trim() : null,
                userId, LocalDateTime.now(), material.getImageUrl()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "材料已被修改，请刷新后重审");
        }

        if (!dto.getPass()) {
            // 【打回联动】M-08：按停留行 id 做单行 CAS（1待审→0进行中），不再按 (student_id,stage) 批量改。
            // 命中才发通知；0 行 = 阶段已被推进/不在待审态（教师改历史阶段材料也算），此时"材料打回"
            // 与"阶段推进"已经错位——不发通知，杜绝"材料已打回但阶段已推进"的矛盾话术。
            // 教师本人档案没有 party_process，只有材料审核，不做阶段回退/站内信。
            PartyDevStep step = partyDevStepMapper.findByIdAny(material.getStepId());
            boolean reverted = false;
            if (student != null && step != null) {
                PartyProcess stay = partyProcessMapper.findCurrentByStudent(student.getId());
                if (stay != null && step.getStage().equals(stay.getStage())) {
                    reverted = partyProcessMapper.revertToInProgress(stay.getId()) > 0;
                }
            }
            if (reverted) {
                sysMessageService.sendMessage(student.getUserId(), "入党材料被打回",
                        "「" + material.getStepName() + "」的材料未通过审核：" + dto.getOpinion().trim());
            }
        }
    }

    // ============================================================
    // 方法 7：profilePage —— 档案分页（与资助/违纪分页同构 + 推导身份）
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

        // ── ⑤ 文案翻译 + 身份推导（批量取数防 N+1）─────────────────
        records.forEach(vo -> {
            vo.setProfileTypeText(PartyProfileType.textOf(vo.getProfileType()));
            vo.setPersonTypeText(vo.getPersonType() != null && vo.getPersonType() == 1 ? "教师" : "学生");
            if (vo.getCurrentStage() != null) {
                vo.setCurrentStageText(PartyStage.textOf(vo.getCurrentStage()));
                // 教师档案没有 party_process，不存在"已提交待审"状态；补录阶段 1~5
                // 统一按"进行中"显示，避免前端把 null 翻译成"未到"。
                if (vo.getPersonType() != null && vo.getPersonType() == 1
                        && vo.getCurrentStage() < PartyStage.FULL_MEMBER.getCode()) {
                    vo.setCurrentStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
                }
            }
        });
        decorateVos(records);
        return new PageResult<>(total, records);
    }

    @Override
    public List<String> branchOptions() {
        // 支部下拉：取已存在支部名称去重（前端 el-select 允许输入新支部，故不是封闭字典）
        return partyProfileMapper.findDistinctBranches();
    }

    /**
     * 列表 VO 批量补推导身份：derivedIdentity/derivedIdentityText + 入党流程档案的 stageProgressText。
     *
     * 【为什么批量】一页最多 100 条，逐条推导会打 N 倍查询；流程行/材料/团员判定各一条 IN 查询取齐后，
     * 推导全在内存，与 develop 详情共用 deriveIdentity 同一事实源。
     */
    private void decorateVos(List<PartyProfileVO> records) {
        if (records.isEmpty()) {
            return;
        }
        List<Long> studentIds = records.stream()
                .map(PartyProfileVO::getStudentId).filter(java.util.Objects::nonNull)
                .distinct().collect(Collectors.toList());
        Map<Long, List<PartyProcess>> rowsByStudent = studentIds.isEmpty() ? Map.of()
                : partyProcessMapper.findByStudentIds(studentIds).stream()
                        .collect(Collectors.groupingBy(PartyProcess::getStudentId));
        List<Long> partyProfileIds = records.stream()
                .filter(r -> r.getStudentId() != null
                        && Integer.valueOf(PartyProfileType.MEMBER.getCode()).equals(r.getProfileType()))
                .map(PartyProfileVO::getId).collect(Collectors.toList());
        Map<Long, List<PartyDevMaterial>> matsByProfile = partyProfileIds.isEmpty() ? Map.of()
                : partyDevMaterialMapper.findActiveByProfileIds(partyProfileIds).stream()
                        .collect(Collectors.groupingBy(PartyDevMaterial::getProfileId));
        List<PartyDevStep> allSteps = partyDevStepMapper.findAllNotDeleted();

        for (PartyProfileVO vo : records) {
            PartyDerivedIdentity identity;
            if (Integer.valueOf(PartyProfileType.PROBATIONARY.getCode()).equals(vo.getProfileType())) {
                identity = PartyDerivedIdentity.PROBATIONARY;   // 存量废止类型：兼容翻译，不再产生新数据
            } else {
                List<PartyProcess> rows = vo.getStudentId() == null ? List.of()
                        : rowsByStudent.getOrDefault(vo.getStudentId(), List.of());
                identity = deriveIdentity(rows, latestActiveRow(rows));
                // 教师档案没有流程行，身份由档案上的 current_stage 推导；不能落入
                // deriveIdentity(空行)=正式党员的兜底。
                if (vo.getStudentId() == null && vo.getCurrentStage() != null) {
                    identity = PartyDerivedIdentity.fromStage(vo.getCurrentStage());
                }
            }
            vo.setDerivedIdentity(identity.getCode());
            vo.setDerivedIdentityText(identity.getText());
            // 终态标记（前端状态列）：推导到正式党员即"流程已毕业"；废止类型恒 false
            vo.setFinished(identity == PartyDerivedIdentity.FULL_MEMBER);

            // 材料进度只在"停留在某个 1~5 阶段"的入党流程档案上出现；教师/已毕业为 null
            boolean showProgress = Integer.valueOf(PartyProfileType.MEMBER.getCode()).equals(vo.getProfileType())
                    && vo.getStudentId() != null
                    && vo.getCurrentStage() != null
                    && vo.getCurrentStage() < PartyStage.FULL_MEMBER.getCode();
            if (showProgress) {
                vo.setStageProgressText(buildProgressText(vo.getCurrentStage(),
                        matsByProfile.getOrDefault(vo.getId(), List.of()), allSteps));
            }
        }
    }

    /**
     * 身份推导唯一入口（列表/详情/我的页共用）：
     * 有停留行 → 按阶段码推导（阶段4=发展对象（接收审批中），阶段6 存量行=正式党员）；
     * 无停留行 → 流程终点态：阶段5 全部推进完成、补录 currentStage=6、或教师本人档案（无流程行）→ 正式党员。
     */
    private PartyDerivedIdentity deriveIdentity(List<PartyProcess> rows, PartyProcess current) {
        if (current != null) {
            return PartyDerivedIdentity.fromStage(current.getStage());
        }
        return PartyDerivedIdentity.FULL_MEMBER;
    }

    /**
     * 停留行（0/1）取"阶段码最大、同阶段 id 最大"的一行：正常流程最多一行，取 max 是对"幽灵 0 行"历史脏数据的防御。
     * M-10：排序规则与 findCurrentByStudent / 列表 curFlowJoin 完全一致（stage 倒序、同阶段 id 倒序），
     * 否则重复活跃行会让列表与详情各取一行、自相矛盾。
     */
    private PartyProcess latestActiveRow(List<PartyProcess> rows) {
        return rows.stream()
                .filter(r -> r.getStageStatus() == PartyStageStatus.IN_PROGRESS.getCode()
                        || r.getStageStatus() == PartyStageStatus.SUBMITTED.getCode())
                .max(Comparator.comparingInt((PartyProcess r) -> r.getStage())
                        .thenComparing(PartyProcess::getId))
                .orElse(null);
    }

    /** 「已传x/应传y·待审z」：x=已传材料的必答步骤数，y=计入必答的步骤数，z=本阶段待审材料数 */
    private String buildProgressText(int stage, List<PartyDevMaterial> materials,
                                     List<PartyDevStep> allSteps) {
        Set<Integer> uploadedStepIds = materials.stream()
                .map(PartyDevMaterial::getStepId).collect(Collectors.toSet());
        int requiredTotal = 0;
        int requiredUploaded = 0;
        Set<Integer> stageStepIds = new LinkedHashSet<>();
        for (PartyDevStep step : allSteps) {
            if (!step.getStage().equals(stage)) continue;
            stageStepIds.add(step.getId());
            if (countsAsRequiredBase(step)) {
                requiredTotal++;
                if (uploadedStepIds.contains(step.getId())) requiredUploaded++;
            }
        }
        long pending = materials.stream().filter(m -> stageStepIds.contains(m.getStepId()))
                .filter(m -> Integer.valueOf(MaterialAuditStatus.PENDING.getCode()).equals(m.getAuditStatus())).count();
        return "已传" + requiredUploaded + "/应传" + requiredTotal + "·待审" + pending;
    }

    /** 该步骤是否"计入必答"：required=1（下线"仅团员"步骤后不再有例外）。submit/advance/进度三处同口径 */
    private boolean countsAsRequiredBase(PartyDevStep step) {
        return step.getRequired() == 1;
    }

    // ============================================================
    // 私有助手 —— 闸与装载
    // ============================================================

    /** 档案类型闸：起只许 1入党流程（团员与"2预备党员"均已下线） */
    private void requireSelectableProfileType(int profileType) {
        if (profileType == PartyProfileType.PROBATIONARY.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "预备党员身份由流程推导，请选择入党流程档案");
        }
        if (profileType != PartyProfileType.MEMBER.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "档案类型只能为 1入党流程 或 3团员");
        }
    }

    /**
     * 入党流程档案装载 + 访问闸（develop 详情/材料/提交共用）：
     * 档案不存在、软删、非入党流程档案、学生访问他人档案、教师跨院访问 —— 全部同一句 404（防探测）。
     */
    private PartyProfile requireDevelopProfile(Long profileId, Long operatorUserId) {
        PartyProfile profile = profileId == null ? null : partyProfileMapper.findByIdAny(profileId);
        if (profile == null || profile.getDeleted() == 1
                || !Integer.valueOf(PartyProfileType.MEMBER.getCode()).equals(profile.getProfileType())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
        }
        boolean teacherProfile = profile.getStudentId() == null;
        if (teacherProfile && (!Integer.valueOf(1).equals(profile.getPersonType()) || profile.getUserId() == null)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
        }
        if (isTeacherActor(operatorUserId)) {
            if (!isAdminNow(operatorUserId)) {
                try {
                    if (teacherProfile) {
                        // 教师档案按账号学院收口：dean/书记本院；辅导员不在教师档案范围
                        assertCollegeInScope(operatorUserId, profile.getUserId());
                    } else {
                        StuStudent student = stuStudentService.findByIdAny(profile.getStudentId());
                        if (student == null) {
                            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
                        }
                        assertStudentInScope(operatorUserId, student.getClassId());
                    }
                } catch (BusinessException e) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
                }
            }
        } else {
            // 学生只能看本人学生档案，不能借 ID 探测教师档案
            if (teacherProfile) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
            }
            StuStudent mine = stuStudentService.findByUserId(operatorUserId);
            if (mine == null || !mine.getId().equals(profile.getStudentId())) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profileId);
            }
        }
        return profile;
    }

    private StuStudent requireStudentOf(PartyProfile profile) {
        StuStudent student = stuStudentService.findByIdAny(profile.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "党团档案不存在: id=" + profile.getId());
        }
        return student;
    }

    /** 未删材料装载（编辑/删除/审核入口）：软删材料对外等于不存在 → 404 */
    private PartyDevMaterial requireActiveMaterial(Long id) {
        PartyDevMaterial material = partyDevMaterialMapper.findByIdAny(id);
        if (material == null || material.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "发展材料不存在: id=" + id);
        }
        return material;
    }

    /** 步骤装载（登记入口）：软删步骤查不到 → 404"发展步骤不存在" */
    private PartyDevStep requireStep(Integer stepId) {
        PartyDevStep step = stepId == null ? null : partyDevStepMapper.findById(stepId);
        if (step == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "发展步骤不存在: id=" + stepId);
        }
        return step;
    }

    /**
     * 材料步骤闸：允许补传"当前阶段及以前"的步骤，禁止上传未来阶段；
     * 当前阶段已提交待审时只冻结当前阶段，历史阶段补充材料仍可上传。
     * current=null 表示学生已到终态（无停留行），此时 1~5 阶段全部开放补传。
     */
    private void assertStudentStageAllowed(PartyProcess current, Integer stepStage, String message) {
        if (stepStage == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
        if (current != null && stepStage > current.getStage()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
        if (current != null && stepStage.equals(current.getStage())
                && PartyStageStatus.of(current.getStageStatus()) == PartyStageStatus.SUBMITTED) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前阶段已提交待审，如需修改请联系老师");
        }
    }

    /** 教师档案阶段闸：只能补传当前阶段及以前，不能提前上传未来阶段 */
    private void assertTeacherStageAllowed(PartyProfile profile, Integer stepStage, String message) {
        int limit = profile.getCurrentStage() == null
                ? PartyStage.FULL_MEMBER.getCode() : profile.getCurrentStage();
        if (stepStage == null || stepStage > limit) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
    }

    /**
     * 图片地址白名单（Service 层硬闸，add/edit/apply 共用）：
     * 仅放行 ① 本地回显前缀（/api-dev、/api 两个 context-path）② OSS bucket 域名（file.oss.bucket+endpoint
     * 均配置才放行，未配置只放 local）。挡住 javascript:/data:/外链——URL 会被前端渲染进 img 标签，
     * 不设白名单等于把 XSS 载荷写进库再原样吐给每个浏览者。
     *
     * @return trim 后的合法地址（落库用返回值，不再碰原始入参）
     */
    private String guardImageUrl(String rawUrl) {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (url.startsWith(LOCAL_VIEW_PREFIX_DEV) || url.startsWith(LOCAL_VIEW_PREFIX_PROD)) {
            return url;
        }
        FileStorageProperties.Oss oss = fileStorageProperties.getOss();
        // 自定义域名/CDN 前缀（file.oss.url-prefix）：配了就必须放行——上传返回的就是这个域名
        if (StringUtils.hasText(oss.getUrlPrefix())) {
            String prefix = oss.getUrlPrefix().trim();
            if (!prefix.endsWith("/")) {
                prefix = prefix + "/";
            }
            if (url.startsWith(prefix)) {
                return url;
            }
        }
        if (StringUtils.hasText(oss.getBucket()) && StringUtils.hasText(oss.getEndpoint())) {
            String endpoint = oss.getEndpoint().trim();
            int schemeEnd = endpoint.indexOf("://");
            if (schemeEnd >= 0) {
                endpoint = endpoint.substring(schemeEnd + 3);     // 配置里写 https://oss-cn-xxx 也能拼对
            }
            if (endpoint.endsWith("/")) {
                endpoint = endpoint.substring(0, endpoint.length() - 1);
            }
            if (url.startsWith("https://" + oss.getBucket().trim() + "." + endpoint + "/")) {
                return url;
            }
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST, "图片地址非法：请使用系统上传接口返回的图片地址");
    }

    /** 教师侧判定：拥有 party:material:audit 权限点即教师（学生授权矩阵里没有该点） */
    private boolean isTeacherActor(Long userId) {
        return sysMenuService.findPermsByUserId(userId).contains(PERM_MATERIAL_AUDIT);
    }

    /** 起始阶段行补开（幂等）：编辑档案把 3→1 时保证"档案有流程"不变式 */
    private void insertStageRowIfAbsent(Long studentId, int stage) {
        if (partyProcessMapper.findByStudent(studentId).isEmpty()) {
            PartyProcess process = new PartyProcess();
            process.setStudentId(studentId);
            process.setStage(stage);
            process.setStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
            process.setEnterDate(LocalDate.now());
            process.setCreateTime(LocalDateTime.now());
            partyProcessMapper.insert(process);
        }
    }

    /** 学号主权在 sys_user.user_no（素材 3.3）：详情联查降级取 null，绝不让展示字段把接口打炸 */
    private String userNoOf(Long userId) {
        if (userId == null) return null;
        try {
            SysUser user = sysUserService.findById(userId);
            return user == null ? null : user.getUserNo();
        } catch (BusinessException e) {
            return null;
        }
    }

    /** 学院名：班级 → edu_class.college；未分班/班级缺失一律 null */
    private String collegeNameOf(Long classId) {
        if (classId == null) return null;
        try {
            EduClassVO clazz = eduClassService.findById(classId);
            return clazz == null ? null : clazz.getCollegeName();
        } catch (BusinessException e) {
            return null;
        }
    }

    /** 教师档案学院名：sys_user.college_id → edu_college；缺失一律 null */
    private String collegeNameOfCollege(Long collegeId) {
        if (collegeId == null) return null;
        try {
            EduCollege college = eduCollegeService.findById(collegeId);
            return college == null ? null : college.getCollegeName();
        } catch (BusinessException e) {
            return null;
        }
    }

    // ============================================================
    // 私有助手 —— 角色与数据范围（沿用口径）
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

    /** 当前登录者是否 admin（数据范围全量的开关，与 assertStudentInScope 同口径） */
    private boolean isAdminNow(Long userId) {
        return sysUserService.findRoleCodes(userId).contains("admin");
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

    /** 教师档案的数据范围复核：admin 全量；dean/书记仅本院教师（整改 18） */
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
            // 未配置归属学院 → -1（空范围恒不匹配，绝不放行为"全部"——边界场景 #22）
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
     * 【边界场景 #22 的"空范围 = 全范围"】XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<PartyProfile> recyclePartyProfilePage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = partyProfileMapper.countRecycle();
        List<PartyProfile> records = partyProfileMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restorePartyProfile(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (partyProfileMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }


    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<PartyDevMaterial> recyclePartyDevMaterialPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = partyDevMaterialMapper.countRecycle();
        List<PartyDevMaterial> records = partyDevMaterialMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restorePartyDevMaterial(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (partyDevMaterialMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

}
