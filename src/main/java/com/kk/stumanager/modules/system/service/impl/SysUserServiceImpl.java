package com.kk.stumanager.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.kk.stumanager.common.cache.UserPermCache;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.system.dto.ChangePassword;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.RoleUserVO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户业务实现类。
 */
@Service
public class SysUserServiceImpl implements SysUserService {

    /** BCrypt 密码加密器（线程安全，可复用） */
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final SysUserMapper sysUserMapper;
    private final UserPermCache permCache;

    public SysUserServiceImpl(SysUserMapper sysUserMapper, UserPermCache permCache) {
        this.sysUserMapper = sysUserMapper;
        this.permCache = permCache;
    }

    @Override
    public PageResult<SysUser> page(SysUserQuery query) {
        // 默认只查"正常"用户：软删用户必须显式传 deleted=1 才出现在回收站视图（防泄漏）
        if (query.getDeleted() == null) query.setDeleted(0);
        // 分页参数默认值 + 偏移量计算（MySQL LIMIT offset, size）
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = sysUserMapper.findCountByQuery(query);
        List<SysUser> records = sysUserMapper.findByQuery(query);
        return new PageResult<>(total, records);
    }

    /**
     * 用户下拉选项数据范围收口（整改 H-20）：把「当前登录者能看哪些账号」翻译成 SQL 范围参数。
     *
     * 安全底线：任何分支都不得返回全量——范围取不到时返回空列表（空范围 ≠ 全范围，踩坑 #22）。
     */
    @Override
    public List<SysUser> optionsInScope(String keyword, Integer userType) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = findRoleCodes(uid);
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        int type = userType == null ? 1 : userType;   // 与旧接口一致：不传默认查教师
        SysUser me = sysUserMapper.findById(uid);

        // ① admin：全量（仍按身份过滤 + 限制条数）
        if (roles.contains("admin")) {
            return sysUserMapper.findOptionsInScope(kw, type, null, null, null, 100);
        }
        // ② dean / 书记：仅本院；未配置归属学院 → 空范围（绝不放行全量）
        if (roles.contains("dean") || roles.contains("secretary")) {
            Long collegeId = me == null ? null : me.getCollegeId();
            if (collegeId == null) {
                return List.of();
            }
            return sysUserMapper.findOptionsInScope(kw, type, collegeId, null, null, 100);
        }
        // ③ 辅导员：查学生 → 仅本班（edu_class.counselor_id）；查教师 → 仅本院
        if (roles.contains("counselor")) {
            if (Integer.valueOf(2).equals(type)) {
                return sysUserMapper.findOptionsInScope(kw, type, null, uid, null, 100);
            }
            Long collegeId = me == null ? null : me.getCollegeId();
            if (collegeId == null) {
                return List.of();
            }
            return sysUserMapper.findOptionsInScope(kw, type, collegeId, null, null, 100);
        }
        // ④ 学生/其他角色：仅本人
        return sysUserMapper.findOptionsInScope(kw, type, null, null, uid, 100);
    }

    @Override
    @Transactional
    public void update(Long id, SysUserUpdate dto) {
        // 基于"查出来的完整实体"修改：只覆盖提交的字段，
        // 未提交的字段保留原值（避免把 NOT NULL 列误写成 null）
        SysUser user = findById(id); // 不存在直接抛 404
        if (dto.getUsername() != null && !dto.getUsername().isBlank()
                && !dto.getUsername().equals(user.getUsername())) {
            assertIdentityAvailable(dto.getUsername().trim(), null, id);
            user.setUsername(dto.getUsername().trim());
        }
        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            user.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
            // 管理员重置密码后，本人下一次请求即被强制改密（不在此处注销会话：Service 层可能无 Web 上下文）
            user.setMustChangePassword(1);
        }
        if (dto.getRealName() != null) user.setRealName(dto.getRealName());
        if (dto.getUserType() != null) user.setUserType(dto.getUserType());
        if (dto.getUserNo() != null && !dto.getUserNo().isBlank()
                && !dto.getUserNo().trim().equals(user.getUserNo())) {
            assertIdentityAvailable(null, dto.getUserNo().trim(), id);
            user.setUserNo(dto.getUserNo().trim());
        }
        if (dto.getCollegeId() != null) user.setCollegeId(dto.getCollegeId());
        // 手机号：前端编辑表单回显的是脱敏值（138****0001），原样提交回来时必须保持原值，
        // 否则会把脱敏串当真实手机号写库（第 31 课整改 3 的配套防护）
        if (dto.getPhone() != null && !MaskUtils.isMasked(dto.getPhone())) user.setPhone(dto.getPhone());
        if (dto.getEmail() != null) user.setEmail(dto.getEmail());
        if (dto.getAvatarUrl() != null && !dto.getAvatarUrl().isBlank()) user.setAvatarUrl(dto.getAvatarUrl());
        if (dto.getGender() != null) user.setGender(dto.getGender());
        if (dto.getBirthDate() != null) user.setBirthDate(dto.getBirthDate());
        if (dto.getIdCard() != null && !MaskUtils.isMasked(dto.getIdCard())) user.setIdCard(dto.getIdCard());
        if (dto.getDepartment() != null) user.setDepartment(dto.getDepartment());
        if (dto.getJobTitle() != null) user.setJobTitle(dto.getJobTitle());
        if (dto.getHireDate() != null) user.setHireDate(dto.getHireDate());
        if (dto.getEducation() != null) user.setEducation(dto.getEducation());
        if (dto.getSpecialty() != null) user.setSpecialty(dto.getSpecialty());
        if (dto.getOfficeLocation() != null) user.setOfficeLocation(dto.getOfficeLocation());
        if (dto.getAddress() != null) user.setAddress(dto.getAddress());
        if (dto.getEmergencyContact() != null) user.setEmergencyContact(dto.getEmergencyContact());
        if (dto.getEmergencyPhone() != null && !MaskUtils.isMasked(dto.getEmergencyPhone())) user.setEmergencyPhone(dto.getEmergencyPhone());
        if (dto.getStatus() != null) user.setStatus(dto.getStatus());
        try {
            sysUserMapper.update(user);
        } catch (DuplicateKeyException e) {
            assertIdentityAvailable(user.getUsername(), user.getUserNo(), id);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "账号或学工号已被占用，请刷新后重试");
        }
        // 停用/启用等状态变化影响权限聚合的存活口径 → 写即删该用户的角色/权限缓存
        permCache.evictUser(id);
    }

    @Override
    public void deleteSoft(Long id) {
        findById(id); // 已删除/不存在 → 404
        sysUserMapper.softDeleteById(id);
        permCache.evictUser(id);
    }

    @Override
    public void deleteSoft(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("请至少选择一个用户");
        }
        sysUserMapper.softDeleteByIds(ids);
        ids.forEach(permCache::evictUser);
    }

    @Override
    @Transactional
    public void deleteHard(Long id) {
        SysUser user = sysUserMapper.findByIdAny(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在: id=" + id);
        }
        // 无需先软删，直接物理删除；两步：先清理角色关联，再物理删除（事务包住）
        sysUserMapper.deleteUserRoles(id);
        sysUserMapper.hardDeleteById(id);
        permCache.evictUser(id);
    }

    @Override
    @Transactional
    public void deleteHard(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("请至少选择一个用户");
        }
        // 无需先软删，批量物理删除（事务包住）
        sysUserMapper.deleteUserRolesByIds(ids);
        sysUserMapper.hardDeleteByIds(ids);
        ids.forEach(permCache::evictUser);
    }

    @Override
    public SysUser findById(Long id) {
        SysUser user = sysUserMapper.findById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在: id=" + id);
        }
        return user;
    }

    /** 不过滤软删、查不到返回 null（供调用方做"存在性预判"，避免用吞异常的方式判断） */
    @Override
    public SysUser findByIdAny(Long id) {
        return id == null ? null : sysUserMapper.findByIdAny(id);
    }

    @Override
    @Transactional
    public Long register(SysUserRegister dto) {
        assertIdentifiersAvailable(dto.getUsername(), null);
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setStatus(0);
        // 自助注册由本人设置密码，无需强制修改
        user.setMustChangePassword(0);
        user.setUserType(2);                       // 自助注册默认学生（老师账号由管理员建）
        user.setPhone(blankToNull(dto.getPhone()));
        user.setEmail(blankToNull(dto.getEmail()));
        user.setCreateTime(LocalDateTime.now());
        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException e) {
            assertIdentityAvailable(user.getUsername(), user.getUserNo(), null);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "账号或学工号已被占用，请刷新后重试");
        }
        return user.getId();
    }

    @Override
    public SysUser findByUsername(String username) {
        return sysUserMapper.findByUsername(username);
    }

    /**
     * 管理员新增用户（第 27 课补齐）。
     *
     * 【知识点：为什么"建用户 + 绑角色"要放一个事务】
     *   用户行和用户-角色关联行必须同时成功：只建了用户没绑角色，会出现"能登录但什么都看不到"
     *   的半成品账号；只绑角色没建用户更不可能。@Transactional 把两步绑成一个原子操作。
     */
    @Override
    @Transactional
    public Long create(SysUserCreate dto) {
        // ① 账号查重（数据库唯一键是最后防线，这里先给友好提示）
        assertIdentifiersAvailable(dto.getUsername(), null);
        // ② 组装并落库（密码必须 BCrypt 加密，明文永不入库）
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setUserType(dto.getUserType() == null ? 1 : dto.getUserType());   // 默认教师
        // ⚠️ 可选字段必须把「空串」归一成 null：user_no 上有唯一键 uk_user_no，
        // 前端不填工号时传的是 ''（不是 null），第一次插入存进 ''，
        // 第二个不填工号的用户就会撞唯一键 → 500 系统异常（第 34 课 E2E 挖出）
        assertIdentifiersAvailable(dto.getUsername(), blankToNull(dto.getUserNo()));
        user.setUserNo(blankToNull(dto.getUserNo()));
        user.setCollegeId(dto.getCollegeId());
        user.setPhone(blankToNull(dto.getPhone()));
        user.setEmail(blankToNull(dto.getEmail()));
        user.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        // 管理员代建账号：初始密码由管理员掌握，本人首次登录必须修改
        user.setMustChangePassword(1);
        user.setCreateTime(LocalDateTime.now());
        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException e) {
            assertIdentityAvailable(user.getUsername(), user.getUserNo(), null);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "账号或学工号已被占用，请刷新后重试");
        }
        // ③ 可选初始角色（覆盖式绑定；不传则建一个无角色账号，稍后手动分配）
        if (dto.getRoleIds() != null && !dto.getRoleIds().isEmpty()) {
            assignRoles(user.getId(), dto.getRoleIds());
        }
        return user.getId();
    }

    /** 空串归一成 null：可选唯一键列（user_no）存空串会让"第二个不填该字段的记录"撞唯一键 */
    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    @Override
    public SysUser login(SysUserLogin dto) {
        // 第 44 课：登录账号 = 用户名 或 学号/工号（user_no）——学生用学号、教师用工号登录，admin 仍用用户名。
        // "查不到"与"密码错"共用一句提示（防账号枚举）。
        SysUser user = sysUserMapper.findByLoginAccount(dto.getUsername());
        if (user == null || !PASSWORD_ENCODER.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() != 0) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已停用");
        }
        // Sa-Token 官方“记住我”模式：持久 Cookie 可跨浏览器重启保留，会话 Cookie 关闭浏览器即失效。
        StpUtil.login(user.getId(), SaLoginParameter.create()
                .setIsLastingCookie(Boolean.TRUE.equals(dto.getRememberMe())));
        // 整改 C-01：返回已认证实体。绝不能让调用方再按 username 回查——
        // 用学号/工号登录时 username 列并不等于入参，回查必为 null。
        return user;
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePassword dto) {
        SysUser user = findById(userId);
        if (!PASSWORD_ENCODER.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "原密码不正确");
        }
        if (PASSWORD_ENCODER.matches(dto.getNewPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "新密码不能与原密码相同");
        }
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setPassword(PASSWORD_ENCODER.encode(dto.getNewPassword()));
        patch.setMustChangePassword(0);
        sysUserMapper.update(patch);
        // 改密成功后所有端重新登录，避免旧会话继续使用
        StpUtil.logout(userId);
    }

    @Override
    public void markMustChangePassword(Long userId) {
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setMustChangePassword(1);
        sysUserMapper.update(patch);
    }

    @Override
    public SysUser getCurrentUser() {
        long userId = StpUtil.getLoginIdAsLong();
        return findById(userId);
    }

    @Override
    public List<String> findRoleCodes(Long userId) {
        // P1-2：业务层一个请求内会反复调用本方法（activity/aid/disc 等模块 3~5 次），走缓存
        List<String> cached = permCache.getRoles(userId);
        if (cached != null) {
            return cached;
        }
        List<String> roles = sysUserMapper.findRoleCodesByUserId(userId);
        permCache.putRoles(userId, roles);
        return roles;
    }

    @Override
    public List<Long> findUserIdsByRoleCode(String roleCode) {
        // 跨模块能力（第 26 课加）：危机事件按等级即时通知书记/管理员，需要"角色 → 用户"反查。
        // 只做转发，不掺业务判断——"该通知谁"是调用方（crisis）的规则。
        return sysUserMapper.findUserIdsByRoleCode(roleCode);
    }

    @Override
    public List<RoleUserVO> findRoleUsers(List<String> roleCodes, Long collegeId) {
        // 空列表直接返回空：XML 里 IN () 是非法 SQL，防御放在这里（调用方不必各自判空）
        if (roleCodes == null || roleCodes.isEmpty()) return List.of();
        return sysUserMapper.findRoleUsers(roleCodes, collegeId);
    }

    /**
     * 为用户分配角色（覆盖式分配）。
     *
     * 第 5 课知识点（事务 @Transactional —— 项目第一次使用）：
     * "清空旧角色 + 插入新角色"是两步数据库写操作，
     * 必须原子执行：任何一步失败，两步一起回滚，
     * 否则会出现"旧角色删了、新角色没插上"的数据不一致。
     */
    @Override
    @Transactional
    public void assignRoles(Long userId, List<Long> roleIds) {
        // 用户不存在直接抛 404（findById 内有校验）
        findById(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException("请至少选择一个角色");
        }
        // 第一步：清空旧角色
        sysUserMapper.deleteUserRoles(userId);
        // 第二步：插入新角色
        for (Long roleId : roleIds) {
            sysUserMapper.insertUserRole(userId, roleId);
        }
        // 覆盖式分配后写即删该用户的角色/权限缓存
        permCache.evictUser(userId);
    }

    /**
     * 追加一个角色（幂等，M-18）。
     *
     * 【与 assignRoles 的区别】assignRoles 是"清空 + 重插"的覆盖式，两个并发调用
     * 会互相删除对方刚插的角色（丢角色）；本方法只做"缺则补插"，
     * 对已有角色零删除，配合 INSERT IGNORE 保证并发安全。
     */
    @Override
    @Transactional
    public void addRoleIfAbsent(Long userId, String roleCode) {
        if (userId == null || roleCode == null || roleCode.isBlank()) {
            return;
        }
        // 已持有该角色 → 幂等返回，不做任何写操作
        if (sysUserMapper.findRoleCodesByUserId(userId).contains(roleCode)) {
            return;
        }
        // 角色不存在（种子未执行）→ 跳过，不阻断业务
        Long roleId = sysUserMapper.findRoleIdByCode(roleCode);
        if (roleId == null) {
            return;
        }
        // INSERT IGNORE：并发下另一方已插入时静默忽略，不会 500
        sysUserMapper.insertUserRoleIgnore(userId, roleId);
        // 新角色生效 → 写即删该用户的角色/权限缓存
        permCache.evictUser(userId);
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<SysUser> recyclePage(int pageNum, int pageSize) {
        return recyclePage(pageNum, pageSize, null);
    }

    @Override
    public PageResult<SysUser> recyclePage(int pageNum, int pageSize, String keyword) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        String filter = blankToNull(keyword);
        long total = sysUserMapper.countRecycle(filter);
        List<SysUser> records = sysUserMapper.findRecycle(offset, pageSize, filter);
        // 用户实体含 BCrypt 密码摘要：回收站出参一律抹掉，绝不外泄
        records.forEach(u -> u.setPassword(null));
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restore(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        SysUser deleted = sysUserMapper.findByIdAny(id);
        if (deleted == null || deleted.getDeleted() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        SysUser usernameOwner = sysUserMapper.findByUsername(deleted.getUsername());
        if (usernameOwner != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "登录账号已被在用账号占用，请先处理占用账号或恢复原账号");
        }
        if (deleted.getUserNo() != null && sysUserMapper.findByUserNoActive(deleted.getUserNo()) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学号或工号已被在用账号占用，请先处理占用账号或恢复原账号");
        }
        try {
            if (sysUserMapper.restoreById(id) == 0) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
            }
        } catch (DuplicateKeyException e) {
            SysUser owner = sysUserMapper.findIdentityOwner(deleted.getUsername(), deleted.getUserNo(), id);
            if (owner != null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "账号或学号/工号已被占用，无法恢复；请联系管理员处理");
            }
            throw new BusinessException(ErrorCode.BAD_REQUEST, "账号或学号/工号已被占用，无法恢复；请刷新后重试");
        }
        // 恢复后角色/权限重新生效 → 写即删
        permCache.evictUser(id);
    }


    @Override
    public void assertIdentifiersAvailable(String username, String userNo) {
        assertIdentityAvailable(username, userNo, null);
    }

    /** 仅返回活跃账号占用状态（软删账号由活跃唯一键让位），不泄露其他账号姓名、ID或凭据。 */
    private void assertIdentityAvailable(String username, String userNo, Long excludeId) {
        SysUser owner = sysUserMapper.findIdentityOwner(blankToNull(username), blankToNull(userNo), excludeId);
        if (owner == null) return;
        if (userNo != null && userNo.equals(username)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学号已存在，不能重复创建");
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST, "该账号或学号/工号已存在，不能重复创建");
    }

}
