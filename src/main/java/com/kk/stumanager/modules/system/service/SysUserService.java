package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.modules.system.dto.ChangePassword;
import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.vo.RoleUserVO;

import java.util.List;

/**
 * 用户业务接口（面向接口编程）。
 */
public interface SysUserService {

    /** 新建/导入学生与教师的统一初始密码（本人首次登录被强制改密，改密前无法使用业务功能） */
    String INITIAL_PASSWORD = "123456";

    /** 分页查询用户（条件均可空；返回 total + 当前页数据） */
    PageResult<SysUser> page(SysUserQuery query);

    /**
     * 用户下拉选项（整改 H-20：按当前登录者的数据范围收口，绝不返回全量）。
     *
     * 范围口径：admin→全量；dean/secretary→本院（sys_user.college_id，取不到学院则返回空）；
     * counselor→本班学生（经 edu_class.counselor_id），查教师则仅本院；其他（学生）→仅本人。
     *
     * @param keyword  关键字（可空）：账号 / 姓名 / 学号工号模糊匹配
     * @param userType 用户身份（可空，1教师/2学生，不传默认 1）
     * @return 范围内的用户列表（最多 100 条，含密码字段由调用方自行脱敏出参）
     */
    List<SysUser> optionsInScope(String keyword, Integer userType);

    /** 管理员编辑用户（账号可改；密码通过本方法重置后，本人下次请求会被强制改密） */
    void update(Long id, SysUserUpdate dto);

    /** 逻辑删除（回收站）：deleted=1，不可登录 */
    void deleteSoft(Long id);

    /** 批量逻辑删除 */
    void deleteSoft(List<Long> ids);

    /** 彻底删除：仅允许对已软删用户执行（先删后清） */
    void deleteHard(Long id);

    /** 批量彻底删除 */
    void deleteHard(List<Long> ids);

    SysUser findById(Long id);

    /**
     * 按主键查询（不过滤软删；查不到返回 null，**不抛异常**）。
     *
     * 新增：给"先判存在性、再决定要不要删"的调用方用。
     * 靠 try-catch 吞 {@link #findById} 的异常来判断存在性是错的——被调方法带 @Transactional 时，
     * 异常穿出内层代理会把当前物理事务标记为 rollback-only，外层提交时抛 UnexpectedRollbackException。
     */
    SysUser findByIdAny(Long id);

    Long register(SysUserRegister dto);

    /**
     * 管理员新增用户（补齐）：账号查重 + BCrypt 加密 + 可选初始角色。
     * 与 register 的区别：可指定身份/学院/角色，且需 system:user:add 权限（Controller 注解）。
     *
     * @return 新用户 id；账号已存在抛 400
     */
    Long create(SysUserCreate dto);

    SysUser findByUsername(String username);

    /** 按学号/工号查未删除账号（跨模块导入匹配用；不存在返回 null）。 */
    SysUser findByUserNo(String userNo);

    /** 核验账号和学工号的活跃占用（软删账号不占位，可复用）；用于创建/导入预检。 */
    void assertIdentifiersAvailable(String username, String userNo);

    /**
     * 查询账号/学号的活跃占用者（软删账号不占位）；不存在返回 null。
     * 与 assertIdentifiersAvailable 的区别：不抛异常，供调用方拼接更具体的重复提示。
     */
    SysUser findIdentityOwner(String username, String userNo);

    SysUser login(SysUserLogin dto);   // 整改 C-01：登录双通道（用户名 或 学号/工号）后返回认证实体，供 Controller 直接使用

    /**
     * 本人修改密码：校验原密码；成功后清除「必须改密」标记并注销该用户全部会话。
     *
     * @throws com.kk.stumanager.common.exception.BusinessException 原密码错误或新密码与原密码相同（400）
     */
    void changePassword(Long userId, ChangePassword dto);

    /** 标记账号下次请求必须改密（新建学生账号、管理员重置密码后使用）。 */
    void markMustChangePassword(Long userId);

    SysUser getCurrentUser();

    /** 用户拥有的角色编码集合（鉴权与展示用） */
    List<String> findRoleCodes(Long userId);

    /** 为用户分配角色（覆盖式：先清空旧角色再插入新角色） */
    void assignRoles(Long userId, List<Long> roleIds);

    /**
     * 追加一个角色（幂等，M-18）：已持有则该角色不动，未持有才补插一条。
     * 与 assignRoles 的区别：**不删任何已有角色**，并发授权不会把用户已有角色弄丢。
     *
     * @param userId   用户 ID
     * @param roleCode 系统角色编码（角色不存在时静默跳过，不阻断业务）
     */
    void addRoleIfAbsent(Long userId, String roleCode);

    /**
     * 按角色编码取用户 id 列表（跨模块能力：危机事件按等级即时通知书记/管理员）。
     * 过滤软删用户与软删/停用角色——通知只发给"当前有效"的账号。
     */
    List<Long> findUserIdsByRoleCode(String roleCode);

    /**
     * 按角色编码 + 学院范围反查用户（含角色名），供跨模块"显示有权限的人"使用。
     *
     * @param roleCodes 角色编码列表（非空；空列表返回空结果，不拼非法 SQL）
     * @param collegeId 学院范围；null = 不限学院（仅适合 admin 这类全局角色）
     */
    List<RoleUserVO> findRoleUsers(List<String> roleCodes, Long collegeId);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的记录 */
    PageResult<SysUser> recyclePage(int pageNum, int pageSize);

    /** 按登录账号、姓名或学号/工号过滤回收站用户记录。 */
    PageResult<SysUser> recyclePage(int pageNum, int pageSize, String keyword);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restore(Long id);

}
