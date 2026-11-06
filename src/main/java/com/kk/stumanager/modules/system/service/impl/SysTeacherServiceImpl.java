package com.kk.stumanager.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.cache.UserPermCache;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.dto.TeacherCreate;
import com.kk.stumanager.modules.system.dto.TeacherImport;
import com.kk.stumanager.modules.system.dto.TeacherImportResult;
import com.kk.stumanager.modules.system.dto.TeacherQuery;
import com.kk.stumanager.modules.system.dto.TeacherUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysTeacherService;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import com.kk.stumanager.modules.system.vo.TeacherExport;
import com.kk.stumanager.modules.system.vo.TeacherVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 教师管理业务实现。
 *
 * 【复用而非另写一套】新增教师走 SysUserService.create()：账号查重、BCrypt 加密、
 * 空串归一成 null（user_no 唯一键踩过坑）这些细节只在那一处实现，教师侧只补"工号即账号"的口径。
 *
 * 【数据范围（本项目统一的三级收口）】
 *   admin                → 全部教师；
 *   dean / secretary     → 本院教师（college_id 取本人归属；没配学院 = 空范围，绝不放开成全量）；
 *   counselor 等其他教师 → 仅本人（教师登录自己账号只看自己那一条）；
 *   学生角色             → 无 system:teacher:* 权限点，Controller 层 403，侧栏也不出入口。
 */
@Slf4j
@Service
public class SysTeacherServiceImpl implements SysTeacherService {

    /** 教师管理可见的角色池（与仪表盘 countTeachers 同一口径）；顺序即"角色优先级" */
    private static final List<String> TEACHER_ROLES = List.of("dean", "secretary", "counselor");

    private final SysUserMapper sysUserMapper;
    private final SysUserService sysUserService;
    private final SysRoleService sysRoleService;
    private final EduCollegeService eduCollegeService;
    private final EduClassService eduClassService;
    private final UserPermCache permCache;

    public SysTeacherServiceImpl(SysUserMapper sysUserMapper, SysUserService sysUserService,
                                 SysRoleService sysRoleService, EduCollegeService eduCollegeService,
                                 EduClassService eduClassService, UserPermCache permCache) {
        this.sysUserMapper = sysUserMapper;
        this.sysUserService = sysUserService;
        this.sysRoleService = sysRoleService;
        this.eduCollegeService = eduCollegeService;
        this.eduClassService = eduClassService;
        this.permCache = permCache;
    }
    /**
     * 自注入的【代理对象】：导入监听器要跨对象调用 create() 才能让 @Transactional 生效，
     * 而 this 是原始对象、会绕过代理（同一坑）。@Lazy 打破构造阶段的自引用循环。
     */
    @Lazy
    @Autowired
    private SysTeacherService sysTeacherService;

    // ============================================================
    // 查询
    // ============================================================

    @Override
    public PageResult<TeacherVO> page(TeacherQuery query) {
        normalizePage(query);
        applyScope(query);
        long total = sysUserMapper.countTeacherByQuery(query);
        List<TeacherVO> records = sysUserMapper.findTeacherByQuery(query);
        records.forEach(TeacherVO::masked);
        return new PageResult<>(total, records);
    }

    @Override
    public TeacherVO findById(Long id) {
        TeacherVO vo = sysUserMapper.findTeacherById(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "教师不存在: id=" + id);
        }
        // 先确认"这条记录在不在我的范围内"：范围内才有 200，越权按 403（不暴露"存在但看不到"）
        TeacherQuery scope = new TeacherQuery();
        applyScope(scope);
        if (!inScope(vo, scope)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权查看该教师");
        }
        return vo.masked();
    }

    // ============================================================
    // 写
    // ============================================================

    @Override
    @Transactional
    public Long create(TeacherCreate dto) {
        return createWithCredential(dto).getId();
    }

    @Override
    @Transactional
    public InitialCredentialVO createWithCredential(TeacherCreate dto) {
        String roleCode = requireTeacherRole(dto.getRoleCode());
        String userNo = dto.getUserNo().trim();
        // 工号查重（只查活跃账号：活跃唯一键 uk_user_no_active 允许软删工号复用）
        sysUserService.assertIdentifiersAvailable(userNo, userNo);
        Long collegeId = resolveCollege(dto.getCollegeId(), roleCode);

        // 班级为可选关联：填写时把该班级的辅导员设为新教师；留空不设置任何班级
        EduClassVO targetClass = null;
        if (dto.getClassId() != null) {
            if (!"counselor".equals(roleCode)) {
                throw new BusinessException("只有辅导员可以设置班级");
            }
            targetClass = eduClassService.findById(dto.getClassId());
            if (targetClass.getCounselorId() != null) {
                throw new BusinessException("班级「" + targetClass.getClassName()
                        + "」已绑定辅导员，请先在班级管理中解除");
            }
            if (collegeId == null) {
                collegeId = targetClass.getCollegeId();
            } else if (!collegeId.equals(targetClass.getCollegeId())) {
                throw new BusinessException("班级不属于所选学院");
            }
        }
        enforceTargetCollege(collegeId);

        String initialPassword = SysUserService.INITIAL_PASSWORD;
        SysUserCreate create = new SysUserCreate();
        create.setUsername(userNo);          // 工号即登录账号（与学生"学号即账号"同口径）
        create.setPassword(initialPassword);
        create.setRealName(dto.getRealName().trim());
        create.setUserType(1);               // 1=教师/管理岗
        create.setUserNo(userNo);
        create.setCollegeId(collegeId);
        create.setPhone(blankToNull(dto.getPhone()));
        create.setEmail(blankToNull(dto.getEmail()));
        create.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        Long userId = sysUserService.create(create);

        SysUserUpdate profile = teacherProfile(dto);
        sysUserService.update(userId, profile);

        rebindTeacherRole(userId, roleCode);
        if (targetClass != null) {
            eduClassService.assignCounselor(targetClass.getId(), userId);
        }
        InitialCredentialVO credential = new InitialCredentialVO();
        credential.setId(userId);
        credential.setAccount(userNo);
        credential.setRealName(dto.getRealName().trim());
        credential.setInitialPassword(initialPassword);
        return credential;
    }

    @Override
    @Transactional
    public void update(Long id, TeacherUpdate dto) {
        SysUser user = sysUserService.findById(id);          // 不存在/已删 → 404
        TeacherQuery scope = new TeacherQuery();
        applyScope(scope);
        if (!inScope(user, scope)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权编辑该教师");
        }
        boolean manager = isScopeManager();
        if (!manager && !id.equals(StpUtil.getLoginIdAsLong())) {
            // 理论上到不了这里（范围本身就是"仅本人"），保留这道断言式防御：越权宁可抛错也不静默改数据
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权编辑该教师");
        }

        // 教师本人自助编辑：只放行手机号与邮箱。姓名/学院/角色/状态属于人事资料，须由管理岗改。
        if (!manager) {
            applyPhoneAndEmail(user, dto);
            sysUserMapper.update(user);
            return;
        }

        if (dto.getUsername() != null || dto.getPassword() != null || dto.getUserNo() != null) {
            if (!manager) throw new BusinessException(ErrorCode.FORBIDDEN, "教师本人不能修改账号或密码");
            com.kk.stumanager.modules.system.dto.SysUserUpdate account = new com.kk.stumanager.modules.system.dto.SysUserUpdate();
            account.setUsername(dto.getUsername());
            account.setPassword(dto.getPassword());
            account.setUserNo(dto.getUserNo());
            sysUserService.update(id, account);
        }

        if (dto.getRealName() != null && !dto.getRealName().isBlank()) {
            user.setRealName(dto.getRealName().trim());
        }
        if (dto.getStatus() != null) {
            user.setStatus(dto.getStatus());
        }
        String targetRole = dto.getRoleCode() != null && !dto.getRoleCode().isBlank()
                ? requireTeacherRole(dto.getRoleCode()) : primaryTeacherRole(id);
        Long targetCollegeId = dto.getCollegeId() != null ? dto.getCollegeId() : user.getCollegeId();
        // 角色改成院长/书记时，即使前端没同时提交学院，也必须重新校验“学院必填”；
        // 院级管理岗也不能借编辑把教师移动到别的学院。
        targetCollegeId = resolveCollege(targetCollegeId, targetRole);
        enforceTargetCollege(targetCollegeId);
        user.setCollegeId(targetCollegeId);
        applyPhoneAndEmail(user, dto);
        applyTeacherProfile(user, dto);
        sysUserMapper.update(user);

        if (dto.getRoleCode() != null && !dto.getRoleCode().isBlank()) {
            rebindTeacherRole(id, targetRole);
        }
    }

    private SysUserUpdate teacherProfile(TeacherCreate dto) {
        SysUserUpdate profile = new SysUserUpdate();
        profile.setGender(dto.getGender());
        profile.setBirthDate(dto.getBirthDate());
        profile.setIdCard(blankToNull(dto.getIdCard()));
        profile.setDepartment(blankToNull(dto.getDepartment()));
        profile.setJobTitle(blankToNull(dto.getJobTitle()));
        profile.setHireDate(dto.getHireDate());
        profile.setEducation(blankToNull(dto.getEducation()));
        profile.setSpecialty(blankToNull(dto.getSpecialty()));
        profile.setOfficeLocation(blankToNull(dto.getOfficeLocation()));
        profile.setAddress(blankToNull(dto.getAddress()));
        profile.setEmergencyContact(blankToNull(dto.getEmergencyContact()));
        profile.setEmergencyPhone(blankToNull(dto.getEmergencyPhone()));
        return profile;
    }

    private void applyTeacherProfile(SysUser user, TeacherUpdate dto) {
        if (dto.getGender() != null) user.setGender(dto.getGender());
        if (dto.getBirthDate() != null) user.setBirthDate(dto.getBirthDate());
        if (dto.getIdCard() != null && !MaskUtils.isMasked(dto.getIdCard())) user.setIdCard(dto.getIdCard().trim());
        if (dto.getDepartment() != null) user.setDepartment(dto.getDepartment().trim());
        if (dto.getJobTitle() != null) user.setJobTitle(dto.getJobTitle().trim());
        if (dto.getHireDate() != null) user.setHireDate(dto.getHireDate());
        if (dto.getEducation() != null) user.setEducation(dto.getEducation().trim());
        if (dto.getSpecialty() != null) user.setSpecialty(dto.getSpecialty().trim());
        if (dto.getOfficeLocation() != null) user.setOfficeLocation(dto.getOfficeLocation().trim());
        if (dto.getAddress() != null) user.setAddress(dto.getAddress().trim());
        if (dto.getEmergencyContact() != null) user.setEmergencyContact(dto.getEmergencyContact().trim());
        if (dto.getEmergencyPhone() != null && !MaskUtils.isMasked(dto.getEmergencyPhone())) user.setEmergencyPhone(dto.getEmergencyPhone().trim());
    }

    @Override
    public void delete(Long id) {
        SysUser user = sysUserService.findById(id);
        if (id.equals(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException("不能删除当前登录用户");
        }
        TeacherQuery scope = new TeacherQuery();
        applyScope(scope);
        if (!inScope(user, scope)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权删除该教师");
        }
        // admin/dean/secretary 之外的角色不可能通过上面的范围校验拿到别人，这里再挡一道"自助删除"
        if (!isScopeManager()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "教师账号仅管理岗可删除");
        }
        sysUserService.deleteSoft(id);
    }

    // ============================================================
    // Excel 导入导出
    // ============================================================

    @Override
    public TeacherImportResult importExcel(InputStream inputStream) {
        //  故意不加 @Transactional：批量导入要"逐行容错"，一行一个事务（监听器内调 create()）
        TeacherImportListener listener = newTeacherListener(false);
        readExcel(inputStream, listener);
        TeacherImportResult result = guardResult(listener.getResult());
        result.setMode("IMPORT");
        result.setCommitted(true);
        result.setPartialSuccess(result.getSuccess() > 0 && result.getFail() > 0);
        return result;
    }

    @Override
    public TeacherImportResult checkImport(InputStream inputStream) {
        // dry-run：与正式导入同一套监听器、同一套规则，只是不落库
        TeacherImportListener listener = newTeacherListener(true);
        readExcel(inputStream, listener);
        TeacherImportResult result = guardResult(listener.getResult());
        result.setMode("CHECK");
        result.setCommitted(false);
        result.setPartialSuccess(false);
        return result;
    }

    @Override
    public List<TeacherExport> buildExportRows(TeacherQuery query) {
        applyScope(query);
        query.setPageNum(null);     // 清空分页参数 → XML 不拼 LIMIT → 按条件全量导出
        query.setPageSize(null);
        query.setOffset(null);
        List<TeacherVO> list = sysUserMapper.findTeacherByQuery(query);
        // VO → 导出行：手机号此处保留明文（导出是已授权的一次性下载，花名册要能直接联系人；
        // 接口出参一律脱敏，见 TeacherVO#masked）
        List<TeacherExport> rows = new ArrayList<>(list.size());
        for (TeacherVO vo : list) {
            TeacherExport row = new TeacherExport();
            row.setUserNo(vo.getUserNo());
            row.setUsername(vo.getUsername());
            row.setRealName(vo.getRealName());
            row.setRoleText(vo.getRoleText());
            row.setCollegeName(vo.getCollegeName());
            row.setPhone(vo.getPhone());
            row.setEmail(vo.getEmail());
            row.setStatusText(Integer.valueOf(1).equals(vo.getStatus()) ? "停用" : "正常");
            row.setCreateTime(vo.getCreateTime() == null ? "" : vo.getCreateTime().toString().replace('T', ' '));
            rows.add(row);
        }
        return rows;
    }

    /** 学院编码 → 学院 ID（导入用）。查不到或已软删都算坏行，绝不臆造一个学院落库 */
    @Override
    public Long resolveCollegeIdByCode(String collegeCode) {
        String code = blankToNull(collegeCode);
        if (code == null) {
            return null;
        }
        EduCollege college = eduCollegeService.findActiveByCode(code);
        if (college == null || Integer.valueOf(1).equals(college.getDeleted())) {
            throw new BusinessException("学院不存在: " + code);
        }
        return college.getId();
    }

    /** 教师角色解析：接受 role_code 或 sys_role.role_name（含"书记"这类常用简称），返回库里的真实编码 */
    @Override
    public String resolveTeacherRoleCode(String roleText) {
        String text = blankToNull(roleText);
        if (text == null) {
            throw new BusinessException("角色不能为空");
        }
        List<SysRole> roles = sysRoleService.findAll();
        // ① 直接命中编码
        for (SysRole role : roles) {
            if (TEACHER_ROLES.contains(role.getRoleCode()) && text.equalsIgnoreCase(role.getRoleCode())) {
                return role.getRoleCode();
            }
        }
        // ② 命中角色名（"辅导员/院长/学工书记"），再兼容"书记"简称
        for (SysRole role : roles) {
            if (TEACHER_ROLES.contains(role.getRoleCode()) && text.equals(role.getRoleName())) {
                return role.getRoleCode();
            }
        }
        if ("书记".equals(text)) {
            return "secretary";
        }
        throw new BusinessException("未知的教师角色: " + text + "（可填 辅导员/院长/学工书记）");
    }

    // ============================================================
    // 私有助手
    // ============================================================

    private TeacherImportListener newTeacherListener(boolean dryRun) {
        // 传代理对象而不是 this：让监听器里每行 create() 都真的走事务
        return new TeacherImportListener(sysTeacherService, sysUserMapper, eduClassService, dryRun);
    }

    private void readExcel(InputStream inputStream, TeacherImportListener listener) {
        try {
            EasyExcel.read(inputStream, TeacherImport.class, listener).sheet().headRowNumber(1).doRead();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("教师导入 Excel 读取失败", e);
            throw new BusinessException("Excel 读取失败，请检查文件格式");
        }
    }

    private TeacherImportResult guardResult(TeacherImportResult result) {
        // 0 行守卫：空文件/错格式的文件 EasyExcel 不抛异常，只会静默解析出 0 行
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        return result;
    }

    /** 分页参数归一（与项目其他列表一致：pageSize 上限 100） */
    private void normalizePage(TeacherQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
    }

    /** 把"当前登录者能看哪些教师"翻译成 SQL 范围参数（空范围 ≠ 全范围，边界场景 #22） */
    private void applyScope(TeacherQuery query) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (roles.contains("admin")) {
            return;                                     // 全量：两个范围参数都不设
        }
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserMapper.findById(uid);
            Long collegeId = me == null ? null : me.getCollegeId();
            // 未配置归属学院 → 收窄成"查不到任何行"，绝不因为漏配而放开全院
            query.setScopeCollegeId(collegeId == null ? -1L : collegeId);
            return;
        }
        query.setScopeSelfId(uid);                      // 辅导员及其余教师：仅本人
    }

    /** 是否具备"管理他人教师资料"的身份（admin / 院长 / 书记） */
    private boolean isScopeManager() {
        List<String> roles = sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
        return roles.contains("admin") || roles.contains("dean") || roles.contains("secretary");
    }

    /** admin 可指定任意学院；院长/书记只能在本人学院内建档或调整，防止横向越权。 */
    private void enforceTargetCollege(Long targetCollegeId) {
        List<String> roles = sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
        if (roles.contains("admin")) {
            return;
        }
        SysUser me = sysUserMapper.findById(StpUtil.getLoginIdAsLong());
        Long ownCollegeId = me == null ? null : me.getCollegeId();
        if (ownCollegeId == null || !ownCollegeId.equals(targetCollegeId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能维护本学院教师");
        }
    }

    /** 记录是否落在范围参数内（内存判定：详情/编辑/删除三处复用同一口径，不各写一遍 SQL） */
    private boolean inScope(TeacherVO vo, TeacherQuery scope) {
        return matchesScope(vo.getCollegeId(), vo.getId(), scope);
    }

    private boolean inScope(SysUser user, TeacherQuery scope) {
        return matchesScope(user.getCollegeId(), user.getId(), scope);
    }

    private boolean matchesScope(Long collegeId, Long userId, TeacherQuery scope) {
        if (scope.getScopeSelfId() != null) {
            return scope.getScopeSelfId().equals(userId);
        }
        if (scope.getScopeCollegeId() != null) {
            return scope.getScopeCollegeId().equals(collegeId);
        }
        return true;                                    // admin：无范围限制
    }

    /** 手机号/邮箱落库前的统一处理：脱敏回显值跳过，空串归一成 null */
    private void applyPhoneAndEmail(SysUser user, TeacherUpdate dto) {
        if (dto.getPhone() != null && !MaskUtils.isMasked(dto.getPhone())) {
            user.setPhone(blankToNull(dto.getPhone()));
        }
        if (dto.getEmail() != null) {
            user.setEmail(blankToNull(dto.getEmail()));
        }
    }

    /** 角色必须是教师角色池内的编码 */
    private String requireTeacherRole(String roleCode) {
        String code = blankToNull(roleCode);
        if (code == null || !TEACHER_ROLES.contains(code.toLowerCase())) {
            throw new BusinessException("教师角色只能是 院长/学工书记/辅导员");
        }
        return code.toLowerCase();
    }

    /** 院长/书记必须有归属学院（本院范围的依据）；辅导员没有学院也允许（范围是"仅本人"） */
    private Long resolveCollege(Long collegeId, String roleCode) {
        if (collegeId == null) {
            if (!"counselor".equals(roleCode)) {
                throw new BusinessException("院长/学工书记必须指定归属学院");
            }
            return null;
        }
        EduCollege college = eduCollegeService.findById(collegeId);   // 不存在 → 404
        return college.getId();
    }

    /** 该用户当前的主教师角色（编辑时未显式提交角色，用它判断"学院是否必填"） */
    private String primaryTeacherRole(Long userId) {
        for (String code : TEACHER_ROLES) {
            if (sysUserService.findRoleCodes(userId).contains(code)) {
                return code;
            }
        }
        return "counselor";
    }

    /**
     * 覆盖式绑定教师角色：只替换 dean/secretary/counselor 这一组，其余角色（如社团负责人）原样保留。
     *
     * 【为什么不直接用 SysUserService.assignRoles】它是"清空全部角色再写入"的覆盖式，
     * 教师管理里改个角色会把该账号的其他身份一起抹掉——那不是本模块的权限范围。
     */
    private void rebindTeacherRole(Long userId, String roleCode) {
        Long roleId = sysUserMapper.findRoleIdByCode(roleCode);
        if (roleId == null) {
            throw new BusinessException("角色不存在或已停用: " + roleCode);
        }
        List<SysRole> current = sysRoleService.findRolesByUserId(userId);
        List<Long> keepIds = new ArrayList<>();
        boolean hasTarget = false;
        int teacherRoleCount = 0;
        for (SysRole role : current) {
            if (TEACHER_ROLES.contains(role.getRoleCode())) {
                teacherRoleCount++;
                if (role.getId().equals(roleId)) {
                    hasTarget = true;
                }
            } else {
                keepIds.add(role.getId());
            }
        }
        if (hasTarget && teacherRoleCount == 1) {
            return;                                     // 角色集没变化 → 一次写库都不做（幂等）
        }
        sysUserMapper.deleteUserRoles(userId);
        for (Long keepId : keepIds) {
            sysUserMapper.insertUserRole(userId, keepId);
        }
        sysUserMapper.insertUserRole(userId, roleId);
        // 角色集发生变化 → 写即删该用户的角色/权限缓存
        permCache.evictUser(userId);
    }

    /** 空串归一成 null：唯一键列（user_no）存空串会让第二条空值记录撞键（边界场景） */
    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
