package com.kk.stumanager.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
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

    public SysUserServiceImpl(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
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

    @Override
    public void update(Long id, SysUserUpdate dto) {
        // 基于"查出来的完整实体"修改：只覆盖提交的字段，
        // 未提交的字段保留原值（避免把 NOT NULL 列误写成 null）
        SysUser user = findById(id); // 不存在直接抛 404
        if (dto.getRealName() != null) user.setRealName(dto.getRealName());
        if (dto.getUserType() != null) user.setUserType(dto.getUserType());
        if (dto.getUserNo() != null) user.setUserNo(dto.getUserNo());
        if (dto.getCollegeId() != null) user.setCollegeId(dto.getCollegeId());
        // 手机号：前端编辑表单回显的是脱敏值（138****0001），原样提交回来时必须保持原值，
        // 否则会把脱敏串当真实手机号写库（第 31 课整改 3 的配套防护）
        if (dto.getPhone() != null && !MaskUtils.isMasked(dto.getPhone())) user.setPhone(dto.getPhone());
        if (dto.getEmail() != null) user.setEmail(dto.getEmail());
        if (dto.getStatus() != null) user.setStatus(dto.getStatus());
        sysUserMapper.update(user);
    }

    @Override
    public void deleteSoft(Long id) {
        findById(id); // 已删除/不存在 → 404
        sysUserMapper.softDeleteById(id);
    }

    @Override
    public void deleteSoft(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("请至少选择一个用户");
        }
        sysUserMapper.softDeleteByIds(ids);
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
    public Long register(SysUserRegister dto) {
        if (sysUserMapper.countByUsername(dto.getUsername()) > 0) {
            throw new BusinessException("登录账号已存在: " + dto.getUsername());
        }
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setStatus(0);
        user.setUserType(2);                       // 自助注册默认学生（老师账号由管理员建）
        user.setPhone(blankToNull(dto.getPhone()));
        user.setEmail(blankToNull(dto.getEmail()));
        user.setCreateTime(LocalDateTime.now());
        sysUserMapper.insert(user);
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
        if (sysUserMapper.countByUsername(dto.getUsername()) > 0) {
            throw new BusinessException("登录账号已存在: " + dto.getUsername());
        }
        // ② 组装并落库（密码必须 BCrypt 加密，明文永不入库）
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(PASSWORD_ENCODER.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setUserType(dto.getUserType() == null ? 1 : dto.getUserType());   // 默认教师
        // ⚠️ 可选字段必须把「空串」归一成 null：user_no 上有唯一键 uk_user_no，
        // 前端不填工号时传的是 ''（不是 null），第一次插入存进 ''，
        // 第二个不填工号的用户就会撞唯一键 → 500 系统异常（第 34 课 E2E 挖出）
        user.setUserNo(blankToNull(dto.getUserNo()));
        user.setCollegeId(dto.getCollegeId());
        user.setPhone(blankToNull(dto.getPhone()));
        user.setEmail(blankToNull(dto.getEmail()));
        user.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        user.setCreateTime(LocalDateTime.now());
        sysUserMapper.insert(user);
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
    public String login(SysUserLogin dto) {
        // 第 44 课：登录账号 = 用户名 或 学号/工号（user_no）——学生用学号、教师用工号登录，admin 仍用用户名。
        // "查不到"与"密码错"共用一句提示（防账号枚举）。
        SysUser user = sysUserMapper.findByLoginAccount(dto.getUsername());
        if (user == null || !PASSWORD_ENCODER.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() != 0) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已停用");
        }
        StpUtil.login(user.getId());
        return StpUtil.getTokenValue();
    }

    @Override
    public SysUser getCurrentUser() {
        long userId = StpUtil.getLoginIdAsLong();
        return findById(userId);
    }

    @Override
    public List<String> findRoleCodes(Long userId) {
        return sysUserMapper.findRoleCodesByUserId(userId);
    }

    @Override
    public List<Long> findUserIdsByRoleCode(String roleCode) {
        // 跨模块能力（第 26 课加）：危机事件按等级即时通知书记/管理员，需要"角色 → 用户"反查。
        // 只做转发，不掺业务判断——"该通知谁"是调用方（crisis）的规则。
        return sysUserMapper.findUserIdsByRoleCode(roleCode);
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
    }
}