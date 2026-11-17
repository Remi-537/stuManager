package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.StuStudentArchiveBatch;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;
import com.kk.stumanager.modules.student.dto.StuStudentQuery;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.vo.StuArchiveLogVO;
import com.kk.stumanager.modules.student.vo.StuStudentExport;
import com.kk.stumanager.modules.student.vo.StuStudentVO;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;

import java.io.InputStream;
import java.util.List;

/**
 * 学生档案业务接口（数据权限第一版 + 跨模块事务建档）。
 *
 * 数据范围规则（架构文档 8.3 的渐进第一步，Service 层手工拼条件）：
 * dean/书记本院 / 辅导员本班 / 学生本人。
 */
public interface StuStudentService {

    /** 分页查询（按当前登录角色自动附加数据范围；记录含账号+班级链信息，身份证脱敏） */
    PageResult<StuStudentVO> page(StuStudentQuery query);

    /** 按 ID 查询（不存在 404；越权 403——学生只能看自己） */
    StuStudentVO findById(Long id);

    /** 按登录账号 ID 查档案（跨模块业务用：leave 等模块按"登录人 → 学生档案"推导身份；不存在返回 null） */
    StuStudent findByUserId(Long userId);

    /** 按学号查档案（跨模块业务用：综测打分模板导入按学号匹配；不存在返回 null） */
    StuStudent findByStudentNo(String studentNo);

    /** 按身份证号查档案（跨模块业务用：征兵学费资助汇总按身份证号匹配；不存在返回 null） */
    StuStudent findByIdCard(String idCard);

    /** 按姓名查档案列表（跨模块业务用：征兵导入无身份证号时的兜底匹配；可能多条，调用方处理重名） */
    List<StuStudent> findByName(String name);

    /** 按档案 ID 查实体（不限删除状态；加：审批/销假推导学生账号与数据权限用，不存在返回 null） */
    StuStudent findByIdAny(Long id);

    /**
     * 按主键批量查档案（消除跨模块"循环里逐生查档案"的 N+1）。
     *
     * @param ids 学生档案 ID 集合；为空返回空列表（不发空 IN 查询）
     * @return 档案列表（顺序不保证与入参一致，调用方按 id 建 Map 使用）
     */
    List<StuStudent> findByIds(List<Long> ids);

    /** 入党流程成功推进后同事务同步政治面貌；仅升级，不改动其他档案字段。 */
    void syncPartyPoliticalStatus(Long studentId, boolean fullMember);

    /** 建档：跨模块事务双写（建登录账号+学生角色+档案），返回档案 ID */
    Long create(StuStudentCreate dto);

    /**
     * 建档并返回初始凭据（统一初始密码 123456，首次登录强制改密）。
     *
     * 未指定密码时使用统一初始密码 123456；无论哪种方式，本人首次登录都必须改密。
     */
    InitialCredentialVO createWithCredential(StuStudentCreate dto);

    /**
     * 用户管理「新增学生」：创建登录账号（身份=学生）+ 学生角色 + 学生档案，同一事务落库。
     *
     * 与 {@link #createWithCredential} 的区别：登录账号与学号可分别指定，密码由管理员填写，
     * 班级可空（未分班）；账号/学号已存在时抛出带具体占用信息的业务异常。
     *
     * @return 新登录账号 ID
     */
    Long createStudentAccount(SysUserCreate dto);

    /** 编辑（studentNo/userId 不可改；class_id 可改=转班） */
    void update(Long id, StuStudentCreate dto);

    /** 逻辑删除 */
    void delete(Long id);

    /** 彻底删除（物理 DELETE） */
    void deleteHard(Long id);

    // ===== ：Excel 导入导出 =====

    /** 批量导入：读 Excel 逐行建档（逐行独立事务，坏行不影响好行），返回统计与错误明细 */
    StuStudentImportResult importExcel(InputStream inputStream);

    /** 带班级映射的正式导入：原班级名称 → 用户确认后的班级 ID */
    StuStudentImportResult importExcel(InputStream inputStream, java.util.Map<String, Long> classMappings);

    /** 导入预检：返回缺失班级列表，供前端弹窗确认“使用已有班级 / 新建班级” */
    StuStudentImportResult precheckImport(InputStream inputStream);

    /** 导入前校验（dry-run，）：只体检不建档，返回校验结果（错误行可回写成 Excel 报告） */
    StuStudentImportResult checkImport(InputStream inputStream);

    /** 导出数据准备：按数据权限范围查询并转换成导出行模型（文件写出在 Controller 做——Service 不碰 HTTP） */
    List<StuStudentExport> buildExportRows(StuStudentQuery query);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的学生档案记录 */
    PageResult<StuStudent> recycleStuStudentPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreStuStudent(Long id);

    // ===== 学生数据归档 =====

    /** 归档数据分页：只查 archived=1 的记录（仍受数据权限约束） */
    PageResult<StuStudentVO> archivePage(StuStudentQuery query);

    /** 整班归档前的待归档名单：本班“毕业 + 未归档 + 未删除”的学生 */
    List<StuStudentVO> archiveCandidates(Long classId);

    /** 单条归档：休学/退学/毕业可归档；已完成归档的不可重复归档 */
    void archive(Long id, String reason);

    /**
     * 整班批量归档：只允许毕业学生；studentIds 必须是该班当前待归档名单的子集。
     *
     * @return 实际归档人数
     */
    int batchArchive(StuStudentArchiveBatch dto);

    /** 某学生的归档操作历史（倒序） */
    List<StuArchiveLogVO> archiveLogs(Long studentId);

}