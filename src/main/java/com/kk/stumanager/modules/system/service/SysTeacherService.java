package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.TeacherCreate;
import com.kk.stumanager.modules.system.dto.TeacherImportResult;
import com.kk.stumanager.modules.system.dto.TeacherQuery;
import com.kk.stumanager.modules.system.dto.TeacherUpdate;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import com.kk.stumanager.modules.system.vo.TeacherExport;
import com.kk.stumanager.modules.system.vo.TeacherVO;

import java.io.InputStream;
import java.util.List;

/**
 * 教师管理业务层（第 51 课）。
 *
 * 【与"用户管理"的分工】用户管理由 admin 管全量账号（含学生账号、角色分配、回收站）；
 * 教师管理是**面向教师这份人事资料**的窗口，因此：
 *   - 数据范围强制收口：admin=全部教师，院长/书记=本院教师，辅导员=仅本人；
 *   - 学生角色看不到本模块（无 system:teacher:list 权限点，侧栏亦不出现）；
 *   - 教师本人可以维护自己的手机号与邮箱，但改不了姓名/学院/角色/状态（那是管理岗的权限）。
 */
public interface SysTeacherService {

    /** 分页查询教师（自动套用登录人的数据范围） */
    PageResult<TeacherVO> page(TeacherQuery query);

    /** 按 ID 查询教师详情（不在数据范围内时抛 403，不存在抛 404） */
    TeacherVO findById(Long id);

    /** 新增教师：工号即登录账号，初始密码统一 123456（首次登录强制改密），并按角色编码绑定角色（同事务） */
    Long create(TeacherCreate dto);

    /**
     * 新增教师并返回一次性初始凭据（初始密码只在本响应中出现一次）。
     * 导入与新增界面用它把密码交给管理员；内部仍复用同一套建档逻辑。
     */
    InitialCredentialVO createWithCredential(TeacherCreate dto);

    /** 编辑教师（范围内才可改；非管理岗本人编辑时只放行手机号与邮箱） */
    void update(Long id, TeacherUpdate dto);

    /** 逻辑删除教师（保留登录账号生命周期独立的项目惯例） */
    void delete(Long id);

    /** 正式导入：逐行建档、逐行容错，返回成功/失败与逐行原因 */
    TeacherImportResult importExcel(InputStream inputStream);

    /** 导入前 dry-run 校验：规则与正式导入完全一致，只是不落库 */
    TeacherImportResult checkImport(InputStream inputStream);

    /** 导出行（与分页同一数据范围，忽略分页参数） */
    List<TeacherExport> buildExportRows(TeacherQuery query);

    /** 学院编码 → 学院 ID（导入用）：编码为空返回 null；不存在或已软删抛 400 */
    Long resolveCollegeIdByCode(String collegeCode);

    /**
     * 教师角色解析（导入用）：接受 role_code 或 sys_role.role_name（含书记简称）。
     *
     * @param roleText Excel 里填的角色文案
     * @return 规范化的角色编码；无法识别时抛 400（不静默兜底成辅导员）
     */
    String resolveTeacherRoleCode(String roleText);
}