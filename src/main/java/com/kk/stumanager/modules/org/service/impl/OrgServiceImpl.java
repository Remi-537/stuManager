package com.kk.stumanager.modules.org.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.org.dto.OrgApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgApplyReject;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberUpdate;
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.dto.OrgUnitQuery;
import com.kk.stumanager.modules.org.entity.OrgApply;
import com.kk.stumanager.modules.org.entity.OrgMember;
import com.kk.stumanager.modules.org.entity.OrgMemberApply;
import com.kk.stumanager.modules.org.entity.OrgMemberApplyType;
import com.kk.stumanager.modules.org.entity.OrgMemberRole;
import com.kk.stumanager.modules.org.entity.OrgMemberStatus;
import com.kk.stumanager.modules.org.entity.OrgApplyStatus;
import com.kk.stumanager.modules.org.entity.OrgApplyType;
import com.kk.stumanager.modules.org.entity.OrgUnit;
import com.kk.stumanager.modules.org.entity.OrgUnitStatus;
import com.kk.stumanager.modules.org.entity.OrgUnitType;
import com.kk.stumanager.modules.org.mapper.OrgApplyMapper;
import com.kk.stumanager.modules.org.mapper.OrgMemberApplyMapper;
import com.kk.stumanager.modules.org.mapper.OrgMemberMapper;
import com.kk.stumanager.modules.org.mapper.OrgUnitMapper;
import com.kk.stumanager.modules.org.service.OrgService;
import com.kk.stumanager.modules.org.vo.MyOrgVO;
import com.kk.stumanager.modules.org.vo.OrgApplyVO;
import com.kk.stumanager.modules.org.vo.OrgMemberApplyVO;
import com.kk.stumanager.modules.org.vo.OrgMemberVO;
import com.kk.stumanager.modules.org.vo.OrgUnitTreeVO;
import com.kk.stumanager.modules.org.vo.OrgUnitVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 组织服务实现（第 35 课）。
 *
 * 【数据范围的两道闸】（docs/13 第 7.3 节）
 *   组织/成员管理闸：正职(1)、团委副书记(3) + 院级管理者（admin / 本院 secretary、student_admin）
 *   活动与名单闸　  ：正职(1)、副职(2)、团委副书记(3) + 院级管理者——副职"能干活，不能动建制"
 * 【身份解析链】sys_user(登录) → stu_student(档案) → org_member.member_role → unit_id 集合；
 *   空范围一律落 [-1]（docs/04 第 22、28 条：空范围 ≠ 全范围）。
 */
@Slf4j
@Service
public class OrgServiceImpl implements OrgService {

    /** 可写组织的院级角色：secretary=院团委书记（教师）、dean=院长（同权）、student_admin=学生管理员 */
    private static final List<String> COLLEGE_WRITE_ROLES = List.of("secretary", "student_admin", "dean");
    /** 可看组织/成员的院级角色（dean/counselor 只读） */
    private static final List<String> COLLEGE_READ_ROLES = List.of("dean", "counselor", "secretary", "student_admin");
    /** 组织/成员审批角色：院团委书记与院长同权（功能权限由菜单 92 给，这里只管数据范围） */
    private static final List<String> COLLEGE_AUDIT_ROLES = List.of("secretary", "dean");
    /** 活动与名单的管理身份：正职/副职/团委副书记 */
    private static final List<Integer> MANAGE_ROLE_CODES = List.of(
            OrgMemberRole.LEADER.getCode(), OrgMemberRole.DEPUTY.getCode(), OrgMemberRole.LEAGUE_DEPUTY.getCode());
    /** 组织与成员的管理身份：正职/团委副书记（副职不能动建制） */
    private static final List<Integer> ADMIN_ROLE_CODES = List.of(
            OrgMemberRole.LEADER.getCode(), OrgMemberRole.LEAGUE_DEPUTY.getCode());
    /** 正职/团委副书记对应的系统角色编码（功能权限由角色给） */
    private static final String LEADER_ROLE_CODE = "club_leader";
    /** 空数据范围占位值：不可能匹配任何组织 */
    private static final long EMPTY_SCOPE = -1L;

    private final OrgUnitMapper orgUnitMapper;
    private final OrgMemberMapper orgMemberMapper;
    private final OrgMemberApplyMapper orgMemberApplyMapper;
    private final OrgApplyMapper orgApplyMapper;
    private final SysUserService sysUserService;
    private final SysRoleService sysRoleService;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysMessageService sysMessageService;

    public OrgServiceImpl(OrgUnitMapper orgUnitMapper, OrgMemberMapper orgMemberMapper,
                          OrgMemberApplyMapper orgMemberApplyMapper, OrgApplyMapper orgApplyMapper,
                          SysUserService sysUserService, SysRoleService sysRoleService,
                          StuStudentService stuStudentService, EduClassService eduClassService,
                          SysMessageService sysMessageService) {
        this.orgUnitMapper = orgUnitMapper;
        this.orgMemberMapper = orgMemberMapper;
        this.orgMemberApplyMapper = orgMemberApplyMapper;
        this.orgApplyMapper = orgApplyMapper;
        this.sysUserService = sysUserService;
        this.sysRoleService = sysRoleService;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysMessageService = sysMessageService;
    }

    // =======================================================================
    // 一、组织（树 / 详情 / CRUD / 解散）
    // =======================================================================

    /** 组织树：除 admin 外只看本院（院级口径）；平铺查回后 O(n) 组装 children */
    @Override
    public List<OrgUnitTreeVO> unitTree() {
        OrgUnitQuery query = new OrgUnitQuery();
        if (!currentRoles().contains("admin")) {
            query.setCollegeId(myCollegeIdOrNone());
        }
        List<OrgUnitTreeVO> all = orgUnitMapper.findList(query);
        all.forEach(this::fillTexts);
        Map<Long, List<OrgUnitTreeVO>> byParent = all.stream()
                .collect(Collectors.groupingBy(OrgUnitTreeVO::getParentId));
        all.forEach(n -> n.setChildren(byParent.getOrDefault(n.getId(), List.of())));
        return all.stream().filter(n -> n.getParentId() != null && n.getParentId() == 0L).toList();
    }

    /** 组织详情：跨院一律 404（防 ID 探测，与危机详情同口径） */
    @Override
    public OrgUnitVO unitDetail(Long id) {
        OrgUnitVO vo = orgUnitMapper.findDetailById(id);
        if (vo == null || !visibleCollege(vo.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "组织不存在: id=" + id);
        }
        fillTexts(vo);
        return vo;
    }

    /** 新建组织：仅院级管理者；组织负责人的产生走申请审批流程，不能绕过审批直接建 */
    @Override
    @Transactional
    public Long createUnit(OrgUnitCreate dto) {
        List<String> roles = currentRoles();
        if (!roles.contains("admin") && !COLLEGE_WRITE_ROLES.stream().anyMatch(roles::contains)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "组织成立请走申请审批流程，不能直接创建");
        }
        Long collegeId = resolveCollegeId(dto.getCollegeId(), roles);

        String unitCode = dto.getUnitCode();
        if (unitCode == null || unitCode.isBlank()) {
            unitCode = "ORG" + System.currentTimeMillis();
        }
        unitCode = unitCode.trim();
        OrgUnit conflict = orgUnitMapper.findActiveByCode(unitCode);
        if (conflict != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织编号 " + unitCode + " 已被组织「" + conflict.getUnitName() + "」(id=" + conflict.getId() + ")占用");
        }
        if (orgUnitMapper.countSameName(dto.getUnitName().trim(), collegeId, null) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "同学院已存在同名组织: " + dto.getUnitName());
        }
        Long parentId = normalizeParent(dto.getParentId(), dto.getUnitType(), collegeId);

        OrgUnit unit = new OrgUnit();
        unit.setUnitCode(unitCode);
        unit.setUnitName(dto.getUnitName().trim());
        unit.setUnitType(dto.getUnitType());
        unit.setParentId(parentId);
        unit.setCollegeId(collegeId);
        unit.setAdvisor(dto.getAdvisor());
        unit.setDescription(dto.getDescription());
        unit.setFoundedDate(dto.getFoundedDate());
        unit.setStatus(OrgUnitStatus.NORMAL.getCode());
        unit.setSort(dto.getSort() == null ? 0 : dto.getSort());
        unit.setCreateTime(LocalDateTime.now());
        try {
            orgUnitMapper.insert(unit);
        } catch (DuplicateKeyException e) {
            OrgUnit owner = orgUnitMapper.findActiveByCodeForShare(unitCode);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织编号 " + unitCode + " 已被组织「" + (owner == null ? "其他组织" : owner.getUnitName()) + "」占用");
        }
        log.info("组织[{}]已创建 college={}", unit.getUnitCode(), collegeId);
        return unit.getId();
    }

    /** 编辑组织：正职/团委副书记（本组织）+ 院级管理者（本院）；编号/类型/上级/学院建后不可改 */
    @Override
    @Transactional
    public void updateUnit(Long id, OrgUnitCreate dto) {
        OrgUnit unit = requireUnitForAdmin(id);
        if (orgUnitMapper.countSameName(dto.getUnitName().trim(), unit.getCollegeId(), id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "同学院已存在同名组织: " + dto.getUnitName());
        }
        unit.setUnitName(dto.getUnitName().trim());
        unit.setAdvisor(dto.getAdvisor());
        unit.setDescription(dto.getDescription());
        unit.setFoundedDate(dto.getFoundedDate());
        unit.setSort(dto.getSort() == null ? unit.getSort() : dto.getSort());
        orgUnitMapper.update(unit);
    }

    /** 删除组织（软删）：仅院级管理者；须无子组织、无在册成员（有人的组织请走解散流程留痕） */
    @Override
    @Transactional
    public void deleteUnit(Long id) {
        requireCollegeWriteUnit(id);
        if (orgUnitMapper.countChildUnits(id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "存在下级组织，请先处理下级组织");
        }
        if (orgMemberMapper.countActiveByUnit(id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织仍有在册成员，请先清空成员或改走解散流程");
        }
        orgUnitMapper.softDeleteById(id);
    }

    /** 直接解散：组织置"已解散" + 全体在册成员置退出（同一事务） */
    @Override
    @Transactional
    public void dissolveUnit(Long id) {
        OrgUnit unit = requireCollegeWriteUnit(id);
        if (unit.getStatus() == OrgUnitStatus.DISSOLVED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织已是解散状态");
        }
        // M-19：有下级组织不允许直接解散（复用 deleteUnit 的同口径校验）
        if (orgUnitMapper.countChildUnits(id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "存在下级组织，请先处理下级组织");
        }
        // M-16：状态流转带 fromStatus 前置条件，0 行 = 已被并发解散
        if (orgUnitMapper.updateStatusIf(id, OrgUnitStatus.NORMAL.getCode(),
                OrgUnitStatus.DISSOLVED.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
        orgMemberMapper.dissolveMembers(id);
        log.info("组织[{}]已解散（管理端直接解散）", unit.getUnitCode());
    }

    // =======================================================================
    // 二、成员
    // =======================================================================

    /** 成员分页：院级角色限本院；组织内身份（正职/副职/团委副书记）限本组织——副职可看名单 */
    @Override
    public PageResult<OrgMemberVO> memberPage(Long unitId, OrgMemberQuery query) {
        OrgUnit unit = requireUnitExists(unitId);
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = currentRoles();
        if (!roles.contains("admin")) {
            if (COLLEGE_READ_ROLES.stream().anyMatch(roles::contains)) {
                // H-15：跨院与"组织不存在"同口径 404（防 ID 探测），不再用 403 泄漏存在性
                if (!myCollegeIdOrNone().equals(unit.getCollegeId())) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "组织不存在: id=" + unitId);
                }
            } else if (!managedUnitIdsByRoles(uid, MANAGE_ROLE_CODES).contains(unit.getId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "仅本组织管理身份可查看成员名单");
            }
        }
        applyPaging(query);
        query.setUnitId(unitId);
        long total = orgMemberMapper.findCountByQuery(query);
        List<OrgMemberVO> records = orgMemberMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    /** 添加成员：正职/团委副书记/院级管理者；正职/副书记入册时补绑 club_leader 系统角色 */
    @Override
    @Transactional
    public Long addMember(Long unitId, OrgMemberCreate dto) {
        OrgUnit unit = requireUnitForAdmin(unitId);
        if (unit.getStatus() == OrgUnitStatus.DISSOLVED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织已解散，不能再添加成员");
        }
        StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + dto.getStudentId());
        }
        OrgMember existing = orgMemberMapper.findByUnitAndStudent(unitId, dto.getStudentId());
        if (existing != null && existing.getStatus() == OrgMemberStatus.ACTIVE.getCode()
                && existing.getDeleted() == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生已在本组织在册");
        }
        OrgMemberRole.of(dto.getMemberRole());   // 非法身份立刻暴露（不返回 null 埋雷）

        OrgMember member = new OrgMember();
        member.setUnitId(unitId);
        member.setStudentId(dto.getStudentId());
        member.setMemberRole(dto.getMemberRole());
        member.setJoinDate(dto.getJoinDate() == null ? LocalDate.now() : dto.getJoinDate());
        member.setStatus(OrgMemberStatus.ACTIVE.getCode());
        member.setRemark(dto.getRemark());
        member.setCreateTime(LocalDateTime.now());
        // H-17：并发重复入册会撞唯一键 uk_unit_student（"先查后插"不是并发保证）——
        // 捕获唯一键冲突翻译成业务 400，别把 DuplicateKeyException 冒成 500
        try {
            if (existing != null) {
                // 复籍：uk_unit_student 是无条件唯一键，已退出/已软删的历史行仍占着它——
                // 直接 insert 会 DuplicateKeyException → 500（第 35 课审查发现的真 bug）
                member.setId(existing.getId());
                if (orgMemberMapper.revive(member) == 0) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生已在本组织在册");
                }
            } else {
                orgMemberMapper.insert(member);
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生已在本组织在册");
        }
        grantLeaderRoleIfNeeded(dto.getMemberRole(), student.getUserId());
        return member.getId();
    }

    /** 编辑成员：改身份 / 置退出（回填退出日期；重新在册则清空退出日期） */
    @Override
    @Transactional
    public void updateMember(Long id, OrgMemberUpdate dto) {
        OrgMember member = orgMemberMapper.findByIdAny(id);
        if (member == null || member.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "成员记录不存在: id=" + id);
        }
        requireUnitForAdmin(member.getUnitId());
        if (dto.getMemberRole() != null) {
            OrgMemberRole.of(dto.getMemberRole());
            member.setMemberRole(dto.getMemberRole());
        }
        if (dto.getStatus() != null) {
            member.setStatus(dto.getStatus());
            member.setQuitDate(dto.getStatus() == OrgMemberStatus.QUIT.getCode() ? LocalDate.now() : null);
        }
        if (dto.getRemark() != null) {
            member.setRemark(dto.getRemark());
        }
        orgMemberMapper.update(member);
        // 升为正职/团委副书记 → 补绑系统角色（幂等）。
        // 置退出时不回收角色：该学生可能在其他组织仍是正职；没有在册成员行时数据范围恒为空，安全。
        if (member.getStatus() == OrgMemberStatus.ACTIVE.getCode()) {
            StuStudent student = stuStudentService.findByIdAny(member.getStudentId());
            if (student != null) {
                grantLeaderRoleIfNeeded(member.getMemberRole(), student.getUserId());
            }
        }
    }

    /** 删除成员行（软删；"置退出"走 updateMember，删除用于纠正误录） */
    @Override
    @Transactional
    public void deleteMember(Long id) {
        OrgMember member = orgMemberMapper.findByIdAny(id);
        if (member == null || member.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "成员记录不存在: id=" + id);
        }
        requireUnitForAdmin(member.getUnitId());
        orgMemberMapper.softDeleteById(id);
    }

    // =======================================================================
    // 三、我的组织 / 申请与审批
    // =======================================================================

    /** 我的组织：无学生档案返回空列表（不是错误——管理岗也会调这个接口） */
    @Override
    public List<MyOrgVO> myOrgs() {
        Long studentId = myStudentIdOrNull();
        if (studentId == null) {
            return List.of();
        }
        List<MyOrgVO> list = orgMemberMapper.findByStudent(studentId);
        list.forEach(vo -> {
            vo.setUnitTypeText(OrgUnitType.textOf(vo.getUnitType()));
            vo.setMyRoleText(OrgMemberRole.textOf(vo.getMyRole()));
        });
        return list;
    }

    /**
     * 当前登录学生是否是该组织的管理身份（正职/副职/团委副书记）。
     *
     * 【第 60 课跨模块能力】活动模块的 club_leader 闸要用它做"限本组织"复核。
     * 口径与 managedUnitIdsByRoles 完全一致，因此这里直接复用同一个私有方法——
     * 两处各写一套判定，早晚会出现"发活动放行、发 PU 拦住"这类不一致。
     */
    @Override
    public boolean isMyManagedUnit(Long unitId) {
        if (unitId == null) {
            return false;
        }
        Long userId = StpUtil.getLoginIdAsLong();
        List<Long> ids = managedUnitIdsByRoles(userId, MANAGE_ROLE_CODES);
        // managedUnitIdsByRoles 空范围落 [-1]，与任何真实组织 ID 都不相等，这里不用额外判空
        return ids.contains(unitId);
    }

    /**
     * 提交申请：归属学院由"档案→班级→学院"推导（前端不传，防伪造）；
     * 解散申请仅组织正职可发起（副部长/成员不行）。
     */
    @Override
    @Transactional
    public Long submitApply(OrgApplyCreate dto) {
        Long uid = StpUtil.getLoginIdAsLong();
        StuStudent stu = stuStudentService.findByUserId(uid);
        if (stu == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号没有学生档案，无法提交组织申请");
        }
        OrgApply apply = new OrgApply();
        apply.setApplicantStudentId(stu.getId());
        apply.setAdvisor(dto.getAdvisor());
        apply.setReason(dto.getReason());
        apply.setStatus(OrgApplyStatus.PENDING.getCode());
        apply.setApplyTime(LocalDateTime.now());
        apply.setCreateTime(LocalDateTime.now());

        if (dto.getApplyType() == OrgApplyType.CREATE.getCode()) {
            if (dto.getUnitType() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择组织类型");
            }
            if (dto.getUnitName() == null || dto.getUnitName().isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请填写组织名称");
            }
            Long collegeId = collegeIdOfStudent(stu);
            if (orgUnitMapper.countSameName(dto.getUnitName().trim(), collegeId, null) > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "同学院已存在同名组织: " + dto.getUnitName());
            }
            apply.setApplyType(OrgApplyType.CREATE.getCode());
            apply.setUnitType(dto.getUnitType());
            apply.setUnitName(dto.getUnitName().trim());
            apply.setParentId(normalizeParent(dto.getParentId(), dto.getUnitType(), collegeId));
            apply.setCollegeId(collegeId);
        } else {
            if (dto.getTargetUnitId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要解散的组织");
            }
            OrgUnit unit = requireUnitExists(dto.getTargetUnitId());
            if (unit.getStatus() == OrgUnitStatus.DISSOLVED.getCode()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "组织已解散");
            }
            OrgMember mine = orgMemberMapper.findActiveByUnitAndStudent(unit.getId(), stu.getId());
            if (mine == null || mine.getMemberRole() != OrgMemberRole.LEADER.getCode()) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "仅组织正职可发起解散申请");
            }
            apply.setApplyType(OrgApplyType.DISSOLVE.getCode());
            apply.setTargetUnitId(unit.getId());
            apply.setUnitName(unit.getUnitName());
            apply.setCollegeId(unit.getCollegeId());
        }
        orgApplyMapper.insert(apply);
        return apply.getId();
    }

    /** 我的申请：按申请人过滤 */
    @Override
    public PageResult<OrgApplyVO> myApplyPage(OrgApplyQuery query) {
        Long studentId = myStudentIdOrNull();
        if (studentId == null) {
            return new PageResult<>(0, List.of());
        }
        query.setApplicantStudentId(studentId);
        applyPaging(query);
        long total = orgApplyMapper.findCountByQuery(query);
        List<OrgApplyVO> records = orgApplyMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    /** 待我审批：secretary 限本院（admin 全量） */
    @Override
    public PageResult<OrgApplyVO> auditApplyPage(OrgApplyQuery query) {
        if (!currentRoles().contains("admin")) {
            query.setCollegeId(myCollegeIdOrNone());
        }
        applyPaging(query);
        long total = orgApplyMapper.findCountByQuery(query);
        List<OrgApplyVO> records = orgApplyMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    /**
     * 审批通过（副作用同一事务）：
     *   成立 → 建 org_unit + 申请人自动成为正职成员 + 补绑 club_leader 系统角色；
     *   解散 → 组织置"已解散" + 全体在册成员置退出。
     * 并发防护：审批 UPDATE 带 status=0 前置条件，双击/双管理员只有一方生效。
     */
    @Override
    @Transactional
    public void approveApply(Long id) {
        OrgApply apply = requireApply(id);
        requireAuditor(apply);
        if (apply.getStatus() != OrgApplyStatus.PENDING.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请不是待审批状态");
        }
        // 副作用的前置校验放在审批 UPDATE 之前：任何失败都整体回滚，申请单保持待审批
        if (apply.getApplyType() == OrgApplyType.CREATE.getCode()) {
            if (orgUnitMapper.countSameName(apply.getUnitName(), apply.getCollegeId(), null) > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "同学院已存在同名组织，请驳回该申请");
            }
        } else {
            OrgUnit target = orgUnitMapper.findByIdAny(apply.getTargetUnitId());
            if (target == null || target.getDeleted() == 1
                    || target.getStatus() == OrgUnitStatus.DISSOLVED.getCode()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "组织不存在或已解散，请驳回该申请");
            }
            // M-19：有下级组织不允许解散（校验放审批 UPDATE 之前：失败整体回滚，申请单保持待审批）
            if (orgUnitMapper.countChildUnits(target.getId()) > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "存在下级组织，请先处理下级组织");
            }
        }
        int updated = orgApplyMapper.updateApprove(id, StpUtil.getLoginIdAsLong(), null);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理");
        }
        if (apply.getApplyType() == OrgApplyType.CREATE.getCode()) {
            createUnitFromApply(apply);
            // H-18：审批结果站内通知申请人（无登录账号则跳过）
            notifyStudent(apply.getApplicantStudentId(), "组织成立申请已通过",
                    "你的组织成立申请（ID=" + apply.getId() + "，" + apply.getUnitName()
                            + "）已通过，你已被设为该组织负责人。");
        } else {
            OrgUnit target = requireUnitExists(apply.getTargetUnitId());
            // M-16：状态流转带 fromStatus 前置条件，0 行 = 已被并发解散
            if (orgUnitMapper.updateStatusIf(target.getId(), OrgUnitStatus.NORMAL.getCode(),
                    OrgUnitStatus.DISSOLVED.getCode()) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
            }
            orgMemberMapper.dissolveMembers(apply.getTargetUnitId());
            // H-18：审批结果站内通知申请人（无登录账号则跳过）
            notifyStudent(apply.getApplicantStudentId(), "组织解散申请已通过",
                    "你的组织解散申请（ID=" + apply.getId() + "，" + apply.getUnitName() + "）已通过，组织已解散。");
        }
        log.info("组织申请[{}]已通过：type={} unitName={}", id, apply.getApplyType(), apply.getUnitName());
    }

    /** 审批驳回：意见必填（DTO 注解已拦），申请单进入终态——要再申请就新建一张申请单 */
    @Override
    @Transactional
    public void rejectApply(Long id, OrgApplyReject dto) {
        OrgApply apply = requireApply(id);
        requireAuditor(apply);
        if (apply.getStatus() != OrgApplyStatus.PENDING.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请不是待审批状态");
        }
        if (dto.getOpinion() == null || dto.getOpinion().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "驳回意见不能为空");
        }
        int updated = orgApplyMapper.updateReject(id, StpUtil.getLoginIdAsLong(), dto.getOpinion());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理");
        }
        // H-18：驳回结果也站内通知申请人（驳回意见随消息带回）
        notifyStudent(apply.getApplicantStudentId(), "组织申请被驳回",
                "你的组织" + OrgApplyType.textOf(apply.getApplyType()) + "申请（ID=" + apply.getId()
                        + "）被驳回，意见：" + dto.getOpinion());
    }

    // =======================================================================
    // 四、入社 / 任职申请（普通学生报名入组织可选部门；在册成员申请任职）
    // =======================================================================

    /**
     * 提交申请：申请人=登录学生档案；同一组织有待审批申请时拦截（不管入社还是任职）。
     * 入社：在册成员不能重复申请；任职：须已在册，targetRole 限 1/2/3 且不能与现身份相同。
     */
    @Override
    @Transactional
    public Long submitMemberApply(OrgMemberApplyCreate dto) {
        StuStudent stu = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong());
        if (stu == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号没有学生档案，无法提交申请");
        }
        OrgUnit unit = requireUnitExists(dto.getUnitId());
        if (unit.getStatus() == OrgUnitStatus.DISSOLVED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织已解散，不能提交申请");
        }
        if (orgMemberApplyMapper.findPendingByUnitAndStudent(unit.getId(), stu.getId()) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已有待审批的申请，请等待审批结果");
        }
        OrgMemberApply apply = new OrgMemberApply();
        apply.setUnitId(unit.getId());
        apply.setStudentId(stu.getId());
        apply.setReason(dto.getReason());
        apply.setStatus(OrgApplyStatus.PENDING.getCode());
        apply.setApplyTime(LocalDateTime.now());
        apply.setCreateTime(LocalDateTime.now());

        if (dto.getApplyType() == OrgMemberApplyType.JOIN.getCode()) {
            if (orgMemberMapper.findActiveByUnitAndStudent(unit.getId(), stu.getId()) != null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "你已是该组织在册成员，无需重复申请");
            }
            apply.setApplyType(OrgMemberApplyType.JOIN.getCode());
        } else {
            OrgMember mine = orgMemberMapper.findActiveByUnitAndStudent(unit.getId(), stu.getId());
            if (mine == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请先加入该组织，再申请任职");
            }
            if (dto.getTargetRole() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择申请身份");
            }
            if (dto.getTargetRole() < OrgMemberRole.LEADER.getCode()
                    || dto.getTargetRole() > OrgMemberRole.LEAGUE_DEPUTY.getCode()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "任职身份只能为正职/副职/团委副书记");
            }
            OrgMemberRole.of(dto.getTargetRole());
            if (dto.getTargetRole().equals(mine.getMemberRole())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "你已是该身份，无需申请");
            }
            apply.setApplyType(OrgMemberApplyType.POSITION.getCode());
            apply.setTargetRole(dto.getTargetRole());
        }
        orgMemberApplyMapper.insert(apply);
        log.info("学生[{}]提交{}申请 unit={}", stu.getName(),
                OrgMemberApplyType.textOf(apply.getApplyType()), unit.getUnitName());
        return apply.getId();
    }

    /** 我的入社/任职申请：按申请人过滤 */
    @Override
    public PageResult<OrgMemberApplyVO> myMemberApplyPage(OrgMemberApplyQuery query) {
        Long studentId = myStudentIdOrNull();
        if (studentId == null) {
            return new PageResult<>(0, List.of());
        }
        query.setApplicantStudentId(studentId);
        applyPaging(query);
        long total = orgMemberApplyMapper.findCountByQuery(query);
        List<OrgMemberApplyVO> records = orgMemberApplyMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    /** 待我审批：院级（secretary/dean/student_admin）按本院；组织管理身份按所管组织；admin 全量 */
    @Override
    public PageResult<OrgMemberApplyVO> auditMemberApplyPage(OrgMemberApplyQuery query) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = currentRoles();
        if (!roles.contains("admin")) {
            if (COLLEGE_READ_ROLES.stream().anyMatch(roles::contains)) {
                query.setCollegeId(myCollegeIdOrNone());
            } else {
                query.setUnitIds(managedUnitIdsByRoles(uid, MANAGE_ROLE_CODES));
            }
        }
        applyPaging(query);
        long total = orgMemberApplyMapper.findCountByQuery(query);
        List<OrgMemberApplyVO> records = orgMemberApplyMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    /**
     * 审批通过（副作用同一事务）：
     *   入社 → 自动入册（rank=5 成员）；任职 → 申请人身份改为目标 rank + 补绑 club_leader 角色。
     * 审批闸：入社=组织管理身份（正职/副职/团委副书记）或院级；任职=组织正职/团委副书记或院级（副职不能批人事）。
     */
    @Override
    @Transactional
    public void approveMemberApply(Long id) {
        OrgMemberApply apply = requireMemberApply(id);
        if (apply.getStatus() != OrgApplyStatus.PENDING.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请不是待审批状态");
        }
        OrgUnit unit = requireUnitExists(apply.getUnitId());
        requireMemberApplyAuditor(apply, unit);
        // 前置校验放在审批 UPDATE 之前：失败即整体回滚，申请单保持待审批
        if (apply.getApplyType() == OrgMemberApplyType.JOIN.getCode()) {
            if (orgMemberMapper.findActiveByUnitAndStudent(unit.getId(), apply.getStudentId()) != null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "申请人已是在册成员，请驳回该申请");
            }
        } else {
            OrgMember member = orgMemberMapper.findActiveByUnitAndStudent(unit.getId(), apply.getStudentId());
            if (member == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "申请人已不在该组织在册，请驳回该申请");
            }
            if (member.getMemberRole().equals(apply.getTargetRole())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "申请人已是该身份，请驳回该申请");
            }
        }
        int updated = orgMemberApplyMapper.updateApprove(id, StpUtil.getLoginIdAsLong(), null);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理");
        }
        if (apply.getApplyType() == OrgMemberApplyType.JOIN.getCode()) {
            OrgMember member = new OrgMember();
            member.setUnitId(unit.getId());
            member.setStudentId(apply.getStudentId());
            member.setMemberRole(OrgMemberRole.MEMBER.getCode());
            member.setJoinDate(LocalDate.now());
            member.setStatus(OrgMemberStatus.ACTIVE.getCode());
            member.setCreateTime(LocalDateTime.now());
            // 曾退过社/被软删过的学生留有历史行占着 uk_unit_student → 同样走复籍，不能直接 insert
            OrgMember old = orgMemberMapper.findByUnitAndStudent(unit.getId(), apply.getStudentId());
            if (old != null) {
                member.setId(old.getId());
                if (orgMemberMapper.revive(member) == 0) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生已在本组织在册");
                }
            } else {
                orgMemberMapper.insert(member);
            }
        } else {
            OrgMember member = orgMemberMapper.findActiveByUnitAndStudent(unit.getId(), apply.getStudentId());
            member.setMemberRole(apply.getTargetRole());
            member.setQuitDate(null);
            orgMemberMapper.update(member);
            StuStudent student = stuStudentService.findByIdAny(apply.getStudentId());
            if (student != null) {
                grantLeaderRoleIfNeeded(apply.getTargetRole(), student.getUserId());
            }
        }
        // H-18：审批结果站内通知申请人（无登录账号则跳过）
        if (apply.getApplyType() == OrgMemberApplyType.JOIN.getCode()) {
            notifyStudent(apply.getStudentId(), "入社申请已通过",
                    "你的入社申请（ID=" + apply.getId() + "，" + unit.getUnitName() + "）已通过，你已成为该组织成员。");
        } else {
            notifyStudent(apply.getStudentId(), "任职申请已通过",
                    "你的任职申请（ID=" + apply.getId() + "，" + unit.getUnitName() + "）已通过，身份："
                            + OrgMemberRole.textOf(apply.getTargetRole()) + "。");
        }
        log.info("入社/任职申请[{}]已通过 type={} unit={}", id, apply.getApplyType(), unit.getUnitName());
    }

    /** 审批驳回：意见必填（DTO 注解已拦）；终态，要再申请就重新提交 */
    @Override
    @Transactional
    public void rejectMemberApply(Long id, OrgApplyReject dto) {
        OrgMemberApply apply = requireMemberApply(id);
        if (apply.getStatus() != OrgApplyStatus.PENDING.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请不是待审批状态");
        }
        OrgUnit unit = requireUnitExists(apply.getUnitId());
        requireMemberApplyAuditor(apply, unit);
        if (dto.getOpinion() == null || dto.getOpinion().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "驳回意见不能为空");
        }
        int updated = orgMemberApplyMapper.updateReject(id, StpUtil.getLoginIdAsLong(), dto.getOpinion());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理");
        }
        // H-18：驳回结果站内通知申请人
        notifyStudent(apply.getStudentId(), "入社/任职申请被驳回",
                "你的" + OrgMemberApplyType.textOf(apply.getApplyType()) + "申请（ID=" + apply.getId()
                        + "）被驳回，意见：" + dto.getOpinion());
    }

    // =======================================================================
    // 私有助手
    // =======================================================================

    /** 当前登录用户的角色编码 */
    private List<String> currentRoles() {
        return sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
    }

    /** 操作人所属学院；未归属落 -1（空范围 ≠ 全范围） */
    private Long myCollegeIdOrNone() {
        SysUser me = sysUserService.findById(StpUtil.getLoginIdAsLong());
        return me.getCollegeId() != null ? me.getCollegeId() : EMPTY_SCOPE;
    }

    /** 操作人的学生档案 ID；无档案返回 null（管理岗/教师账号） */
    private Long myStudentIdOrNull() {
        StuStudent stu = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong());
        return stu == null ? null : stu.getId();
    }

    /** 详情可见性：admin 全量；其他人只看本院（跨院一律 404，防 ID 探测） */
    private boolean visibleCollege(Long collegeId) {
        if (currentRoles().contains("admin")) {
            return true;
        }
        return myCollegeIdOrNone().equals(collegeId);
    }

    /** 组织归属学院：admin 可指定（此时必填）；secretary/student_admin 强制本院（院级口径） */
    private Long resolveCollegeId(Long dtoCollegeId, List<String> roles) {
        if (roles.contains("admin")) {
            if (dtoCollegeId == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择挂靠学院");
            }
            return dtoCollegeId;
        }
        Long mine = myCollegeIdOrNone();
        if (mine == EMPTY_SCOPE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法确定组织归属");
        }
        return mine;
    }

    /** 我任指定身份的组织 ID 集合（含其下属部门：学生会负责人管得到部门）；空落 [-1] */
    private List<Long> managedUnitIdsByRoles(Long userId, List<Integer> roleCodes) {
        StuStudent stu = stuStudentService.findByUserId(userId);
        if (stu == null) {
            return List.of(EMPTY_SCOPE);
        }
        List<Long> ids = orgMemberMapper.findManagedUnitIds(stu.getId(), roleCodes);
        if (ids == null || ids.isEmpty()) {
            return List.of(EMPTY_SCOPE);
        }
        List<Long> children = orgUnitMapper.findChildUnitIds(ids);
        if (children == null || children.isEmpty()) {
            return ids;
        }
        return Stream.concat(ids.stream(), children.stream()).distinct().toList();
    }

    /** 组织存在性（含软删判断） */
    private OrgUnit requireUnitExists(Long id) {
        OrgUnit unit = orgUnitMapper.findByIdAny(id);
        if (unit == null || unit.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "组织不存在: id=" + id);
        }
        return unit;
    }

    /**
     * 组织/成员管理闸（正职/团委副书记 + 院级管理者）。
     * dean/counselor 没有写权限点，到不了这里（注解先拦）。
     */
    private OrgUnit requireUnitForAdmin(Long id) {
        OrgUnit unit = requireUnitExists(id);
        List<String> roles = currentRoles();
        if (roles.contains("admin")) {
            return unit;
        }
        if (COLLEGE_WRITE_ROLES.stream().anyMatch(roles::contains)) {
            if (myCollegeIdOrNone().equals(unit.getCollegeId())) {
                return unit;
            }
            // H-15：跨院与"组织不存在"同口径 404（防 ID 探测）；角色不足才 403（见下方兜底）
            throw new BusinessException(ErrorCode.NOT_FOUND, "组织不存在: id=" + id);
        }
        if (managedUnitIdsByRoles(StpUtil.getLoginIdAsLong(), ADMIN_ROLE_CODES).contains(unit.getId())) {
            return unit;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "仅组织正职/团委副书记或院级管理员可维护本组织");
    }

    /** 删除/直接解散的闸：仅院级管理者（admin / 本院 secretary、student_admin）；组织负责人走解散申请 */
    private OrgUnit requireCollegeWriteUnit(Long id) {
        OrgUnit unit = requireUnitExists(id);
        List<String> roles = currentRoles();
        if (roles.contains("admin")) {
            return unit;
        }
        if (COLLEGE_WRITE_ROLES.stream().anyMatch(roles::contains)) {
            if (myCollegeIdOrNone().equals(unit.getCollegeId())) {
                return unit;
            }
            // H-15：跨院与"组织不存在"同口径 404（防 ID 探测）
            throw new BusinessException(ErrorCode.NOT_FOUND, "组织不存在: id=" + id);
        }
        // 角色不足才是 403（与"是不是自己学院"无关）
        throw new BusinessException(ErrorCode.FORBIDDEN, "仅院级管理员可删除/解散组织");
    }

    /** 审批闸：admin 全量；secretary（院团委书记）与 dean（院长）同权，限本院 */
    private void requireAuditor(OrgApply apply) {
        List<String> roles = currentRoles();
        if (roles.contains("admin")) {
            return;
        }
        if (COLLEGE_AUDIT_ROLES.stream().anyMatch(roles::contains)
                && myCollegeIdOrNone().equals(apply.getCollegeId())) {
            return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "组织审批由本院团委（书记）/院长负责");
    }

    /** 申请存在性 */
    private OrgApply requireApply(Long id) {
        OrgApply apply = orgApplyMapper.findByIdAny(id);
        if (apply == null || apply.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在: id=" + id);
        }
        return apply;
    }

    /** 上级组织合法性：学生会/团委可作上级（部门挂在对应类别下、类型一致）、必须同学院；顶层传 0/空 */
    private Long normalizeParent(Long parentId, Integer unitType, Long collegeId) {
        if (parentId == null || parentId == 0L) {
            return 0L;
        }
        if (unitType != null && unitType == OrgUnitType.CLUB.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "社团不支持上级组织");
        }
        OrgUnit parent = orgUnitMapper.findByIdAny(parentId);
        if (parent == null || parent.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "上级组织不存在: id=" + parentId);
        }
        // 第 47 课：团委与学生会同为"有部门的组织"，部门类型必须与上级一致（团委部门挂团委、学生会部门挂学生会）
        if (parent.getUnitType() != OrgUnitType.STUDENT_UNION.getCode()
                && parent.getUnitType() != OrgUnitType.LEAGUE.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上级组织必须是学生会或团委");
        }
        if (unitType != null && !unitType.equals(parent.getUnitType())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "部门类型必须与上级组织一致");
        }
        if (!parent.getCollegeId().equals(collegeId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上级组织与组织必须同学院");
        }
        return parentId;
    }

    /** 归属学院推导链：学生档案 → 班级 → 学院 */
    private Long collegeIdOfStudent(StuStudent stu) {
        if (stu.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请先完成班级归属，再提交组织申请");
        }
        EduClassVO clazz = eduClassService.findById(stu.getClassId());
        if (clazz == null || clazz.getCollegeId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "班级信息异常，无法确定学院归属");
        }
        return clazz.getCollegeId();
    }

    /** 成立申请的副作用：建组织 + 申请人自动成为正职成员 + 补绑 club_leader 系统角色 */
    private void createUnitFromApply(OrgApply apply) {
        OrgUnit unit = new OrgUnit();
        String code = "ORG" + System.currentTimeMillis();
        if (orgUnitMapper.countByCode(code, null) > 0) {
            code = code + "X";   // 同毫秒撞号兜底（uk_unit_code 是最后防线）
        }
        unit.setUnitCode(code);
        unit.setUnitName(apply.getUnitName());
        unit.setUnitType(apply.getUnitType());
        unit.setParentId(apply.getParentId() == null ? 0L : apply.getParentId());
        unit.setCollegeId(apply.getCollegeId());
        unit.setAdvisor(apply.getAdvisor());
        unit.setFoundedDate(LocalDate.now());
        unit.setStatus(OrgUnitStatus.NORMAL.getCode());
        unit.setSort(0);
        unit.setCreateTime(LocalDateTime.now());
        try {
            orgUnitMapper.insert(unit);
        } catch (DuplicateKeyException e) {
            OrgUnit owner = orgUnitMapper.findActiveByCodeForShare(code);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织编号 " + code + " 已被"
                    + (owner == null ? "其他组织" : "组织「" + owner.getUnitName() + "」(id=" + owner.getId() + ")") + "占用");
        }

        OrgMember member = new OrgMember();
        member.setUnitId(unit.getId());
        member.setStudentId(apply.getApplicantStudentId());
        member.setMemberRole(OrgMemberRole.LEADER.getCode());
        member.setJoinDate(LocalDate.now());
        member.setStatus(OrgMemberStatus.ACTIVE.getCode());
        member.setCreateTime(LocalDateTime.now());
        orgMemberMapper.insert(member);

        StuStudent applicant = stuStudentService.findByIdAny(apply.getApplicantStudentId());
        if (applicant != null) {
            grantLeaderRoleIfNeeded(OrgMemberRole.LEADER.getCode(), applicant.getUserId());
        }
    }

    /** 正职/团委副书记 → 确保持有 club_leader 系统角色（并集保护已有角色，幂等） */
    private void grantLeaderRoleIfNeeded(Integer memberRole, Long userId) {
        if (memberRole != OrgMemberRole.LEADER.getCode()
                && memberRole != OrgMemberRole.LEAGUE_DEPUTY.getCode()) {
            return;
        }
        List<String> codes = sysUserService.findRoleCodes(userId);
        if (codes.contains(LEADER_ROLE_CODE)) {
            return;
        }
        Map<String, Long> byCode = sysRoleService.findAll().stream()
                .collect(Collectors.toMap(SysRole::getRoleCode, SysRole::getId, (a, b) -> a));
        Long clubLeaderRoleId = byCode.get(LEADER_ROLE_CODE);
        if (clubLeaderRoleId == null) {
            log.warn("角色[{}]不存在（lesson35 种子未执行），跳过授权", LEADER_ROLE_CODE);
            return;
        }
        // M-18：只补插缺失的 club_leader（INSERT IGNORE），不再"全删再插"——
        // 旧写法 assignRoles 先清空再插入，并发授权会把用户已有角色删掉
        sysUserService.addRoleIfAbsent(userId, LEADER_ROLE_CODE);
    }

    /** H-18：站内通知学生（无登录账号则跳过，不阻断业务） */
    private void notifyStudent(Long studentId, String title, String content) {
        if (studentId == null) {
            return;
        }
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student == null || student.getUserId() == null) {
            log.info("站内信跳过：学生[{}]无有效登录账号", studentId);
            return;
        }
        sysMessageService.sendMessage(student.getUserId(), title, truncate500(content));
    }

    /** sys_message.content 是 VARCHAR(500)：超长会 1406 报错并回滚业务，发送前统一截断（H-18） */
    private static String truncate500(String content) {
        if (content == null || content.length() <= 500) {
            return content;
        }
        return content.substring(0, 500);
    }

    /** 申请存在性（入社/任职申请） */
    private OrgMemberApply requireMemberApply(Long id) {
        OrgMemberApply apply = orgMemberApplyMapper.findByIdAny(id);
        if (apply == null || apply.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在: id=" + id);
        }
        return apply;
    }

    /** 入社/任职申请的审批闸：院级（本院 secretary/dean/student_admin）或组织内对应管理身份 */
    private void requireMemberApplyAuditor(OrgMemberApply apply, OrgUnit unit) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = currentRoles();
        if (roles.contains("admin")) {
            return;
        }
        boolean collegeLevel = COLLEGE_WRITE_ROLES.stream().anyMatch(roles::contains)
                && myCollegeIdOrNone().equals(unit.getCollegeId());
        if (collegeLevel) {
            return;
        }
        boolean join = apply.getApplyType() == OrgMemberApplyType.JOIN.getCode();
        List<Integer> required = join ? MANAGE_ROLE_CODES : ADMIN_ROLE_CODES;
        if (managedUnitIdsByRoles(uid, required).contains(unit.getId())) {
            return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN,
                join ? "入社申请由组织管理身份或院级审批" : "任职申请由组织正职/团委副书记或院级审批");
    }

    /** 分页兜底（成员） */
    private void applyPaging(OrgMemberQuery query) {
        int pageNum = (query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query.getPageSize() == null || query.getPageSize() < 1) ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);
    }

    /** 分页兜底（申请） */
    private void applyPaging(OrgApplyQuery query) {
        int pageNum = (query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query.getPageSize() == null || query.getPageSize() < 1) ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);
    }

    /** 分页兜底（入社/任职申请） */
    private void applyPaging(OrgMemberApplyQuery query) {
        int pageNum = (query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query.getPageSize() == null || query.getPageSize() < 1) ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);
    }

    /** 文案出库（树节点） */
    private void fillTexts(OrgUnitTreeVO vo) {
        vo.setUnitTypeText(OrgUnitType.textOf(vo.getUnitType()));
        vo.setStatusText(OrgUnitStatus.textOf(vo.getStatus()));
    }

    /** 文案出库（详情） */
    private void fillTexts(OrgUnitVO vo) {
        vo.setUnitTypeText(OrgUnitType.textOf(vo.getUnitType()));
        vo.setStatusText(OrgUnitStatus.textOf(vo.getStatus()));
    }

    /** 文案出库（成员行） */
    private void fillTexts(OrgMemberVO vo) {
        vo.setMemberRoleText(OrgMemberRole.textOf(vo.getMemberRole()));
        vo.setStatusText(OrgMemberStatus.textOf(vo.getStatus()));
    }

    /** 文案出库（申请行） */
    private void fillTexts(OrgApplyVO vo) {
        vo.setApplyTypeText(OrgApplyType.textOf(vo.getApplyType()));
        vo.setUnitTypeText(OrgUnitType.textOf(vo.getUnitType()));
        vo.setStatusText(OrgApplyStatus.textOf(vo.getStatus()));
    }

    /** 文案出库（入社/任职申请行） */
    private void fillTexts(OrgMemberApplyVO vo) {
        vo.setApplyTypeText(OrgMemberApplyType.textOf(vo.getApplyType()));
        vo.setUnitTypeText(OrgUnitType.textOf(vo.getUnitType()));
        vo.setTargetRoleText(vo.getTargetRole() == null ? null : OrgMemberRole.textOf(vo.getTargetRole()));
        vo.setStatusText(OrgApplyStatus.textOf(vo.getStatus()));
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<OrgUnit> recycleOrgUnitPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = orgUnitMapper.countRecycle();
        List<OrgUnit> records = orgUnitMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreOrgUnit(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        OrgUnit deleted = orgUnitMapper.findByIdAny(id);
        if (deleted == null || deleted.getDeleted() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        OrgUnit conflict = orgUnitMapper.findActiveByCode(deleted.getUnitCode());
        if (conflict != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "组织编号 " + deleted.getUnitCode()
                    + " 已被组织「" + conflict.getUnitName() + "」(id=" + conflict.getId() + ")占用，请先删除占用记录再恢复");
        }
        if (orgUnitMapper.restoreById(id) == 0) throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
    }


    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<OrgMember> recycleOrgMemberPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = orgMemberMapper.countRecycle();
        List<OrgMember> records = orgMemberMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreOrgMember(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (orgMemberMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

    /** 跨模块：学生当前在册的最高组织身份码（评奖组织任职资格线）。 */
    @Override
    public Integer highestRole(Long studentId) {
        return studentId == null ? null : orgMemberMapper.findHighestRole(studentId);
    }

}
