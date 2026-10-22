package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.TeacherQuery;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.vo.RoleUserVO;
import com.kk.stumanager.modules.system.vo.TeacherVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户数据访问层（Mapper）。
 *
 * SQL 已迁移至 resources/mapper/system/SysUserMapper.xml（SQL 与 Java 分离，XML 按模块分目录）。
 * 接口只保留方法签名：XML 的 id 与方法名一一对应，参数自动绑定。
 */
@Mapper
public interface SysUserMapper {

    // ===== 查询 =====

    List<SysUser> findAll();

    /** 按条件查询用户（动态 SQL + 分页 LIMIT；deleted 空=全部） */
    List<SysUser> findByQuery(SysUserQuery query);

    /** 按条件统计总数（分页 total 用） */
    long findCountByQuery(SysUserQuery query);

    /**
     * 用户下拉选项（整改 H-20：按当前登录者的数据范围收口，绝不放行全量）。
     *
     * 三个范围参数由 Service 按角色择一传入（collegeId=本院 / counselorId=本班学生 / selfId=仅本人），
     * 全部为 null 时才是全量（仅 admin 会走到）。
     *
     * @param keyword     关键字（可空）：账号 / 姓名 / 学号工号模糊匹配
     * @param userType    用户身份（可空）：1教师 2学生
     * @param collegeId   本院范围（可空）：sys_user.college_id = 该值
     * @param counselorId 本班范围（可空）：该辅导员所带班级（edu_class.counselor_id）下的学生
     * @param selfId      仅本人范围（可空）：sys_user.id = 该值
     * @param limit       返回条数上限
     */
    List<SysUser> findOptionsInScope(@Param("keyword") String keyword,
                                     @Param("userType") Integer userType,
                                     @Param("collegeId") Long collegeId,
                                     @Param("counselorId") Long counselorId,
                                     @Param("selfId") Long selfId,
                                     @Param("limit") int limit);

    /** 只查未删除的用户（登录/详情/软删前校验） */
    SysUser findById(Long id);

    /** 不限删除状态查用户（彻底删除前校验用） */
    SysUser findByIdAny(Long id);

    /** 登录按账号查（只查未删除） */
    SysUser findByUsername(String username);
    SysUser findByUserNoActive(@Param("userNo") String userNo);

    /**
     * 登录账号双通道（第 44 课）：用户名 或 学号/工号（user_no）都命中；只查未删除。
     *
     * @return 命中的用户；查不到返回 null（调用方与"密码错"共用一句提示，防账号枚举）
     */
    SysUser findByLoginAccount(String account);

    /** 统计账号占用（含已删） */
    int countByUsername(String username);

    /** 统计工号占用（含已删：user_no 唯一键不含 deleted，软删行仍占键，教师建档前必须查） */
    int countByUserNo(@Param("userNo") String userNo);

    /** 身份占用检查，包含已删；排除本人并使用当前读定位并发冲突。 */
    SysUser findIdentityOwner(@Param("username") String username, @Param("userNo") String userNo,
                              @Param("excludeId") Long excludeId);

    // ===== 教师管理（第 51 课）：同表不同视角，SQL 里固定"教师角色池 + user_type=1" =====

    /**
     * 教师分页/导出查询（一次 SQL 带出角色编码串、角色中文名与学院名，避免逐行查角色的 N+1）。
     *
     * @param query 查询条件；scopeCollegeId/scopeSelfId 由 Service 按登录人角色填充，pageNum/pageSize 为空时不分页（导出）
     */
    List<TeacherVO> findTeacherByQuery(TeacherQuery query);

    /** 教师总数（与 findTeacherByQuery 同一套 WHERE，分页 total 用） */
    long countTeacherByQuery(TeacherQuery query);

    /** 按 ID 查单个教师（不带数据范围，范围由 Service 在内存里判定，口径与编辑/删除一致） */
    TeacherVO findTeacherById(@Param("id") Long id);

    // ===== 写 =====

    int insert(SysUser user);

    /** 管理员编辑（账号/密码不在本更新内） */
    int update(SysUser user);

    /** 软删除（回收站） */
    int softDeleteById(Long id);

    /** 批量软删除 */
    int softDeleteByIds(@Param("ids") List<Long> ids);

    /** 彻底删除（物理删除，无需先软删） */
    int hardDeleteById(Long id);

    /** 批量彻底删除 */
    int hardDeleteByIds(@Param("ids") List<Long> ids);

    // ===== 用户-角色关联 =====

    /** 查询用户拥有的角色编码集合（Sa-Token 鉴权数据源用） */
    List<String> findRoleCodesByUserId(Long userId);

    /** 按角色编码查角色 ID（M-18：补插缺失角色前先解析 roleId；只认未软删/未停用角色） */
    Long findRoleIdByCode(@Param("roleCode") String roleCode);

    /** 清空用户的全部角色 */
    int deleteUserRoles(Long userId);

    /** 批量清空用户-角色关联 */
    int deleteUserRolesByIds(@Param("ids") List<Long> ids);

    /** 给用户插入一条角色绑定 */
    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /** 给用户补插一条角色绑定（幂等：撞 uk_user_role(user_id, role_id) 静默忽略，M-18） */
    int insertUserRoleIgnore(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /** 按角色编码取未删除用户 id（跨模块通知用：危机事件通知书记/管理员） */
    List<Long> findUserIdsByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 按角色编码 + 学院范围反查用户（含角色名）。
     *
     * 请假流程图用它把"配置的审批角色"翻译成"具体是谁"；
     * 调用方必须保证 roleCodes 非空（空列表会拼出非法 SQL），
     * collegeId 为 null 表示不限学院（仅适合 admin 这类全局角色）。
     */
    List<RoleUserVO> findRoleUsers(@Param("roleCodes") List<String> roleCodes,
                                   @Param("collegeId") Long collegeId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<SysUser> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize,
                              @Param("keyword") String keyword);

    /** 回收站总数 */
    long countRecycle(@Param("keyword") String keyword);

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}
