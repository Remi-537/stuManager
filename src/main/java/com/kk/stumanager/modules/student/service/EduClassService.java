package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduClassImportResult;
import com.kk.stumanager.modules.student.dto.EduClassQuery;
import com.kk.stumanager.modules.student.vo.EduClassExport;
import com.kk.stumanager.modules.student.vo.EduClassVO;

import java.io.InputStream;
import java.util.List;
import com.kk.stumanager.modules.student.entity.EduClass;

/**
 * 班级业务接口（手写 SQL 风格）。
 *
 * 本课新知识点（与专业模块的两处差异）：
 * ① 分页条件多 majorId / grade 两个过滤；
 * ② create/update 做三级一致性校验：专业必须属于所选学院。
 */
public interface EduClassService {

    /** 分页查询（keyword 模糊 + collegeId/majorId/grade 过滤，默认只查未删除；记录带学院名+专业名） */
    PageResult<EduClassVO> page(EduClassQuery query);

    /**
     * 下拉专用：全部未删除班级（不分页、无上限；记录带学院名+专业名）。
     *
     * 供 /edu/class/options 使用：前端下拉需要全量选项做本地模糊匹配，
     * 而 page() 的分页上限是 100 条（架构文档 9.2），全校班级超过 100 时下拉会丢数据。
     */
    List<EduClassVO> listOptions();

    /** 按 ID 查询（不存在抛 404；带学院名+专业名） */
    EduClassVO findById(Long id);

    /** 按编码查未删除班级（教师导入解析用）；不存在返回 null */
    EduClass findActiveByCode(String classCode);

    /** 绑定班级辅导员（教师导入建档用）；班级不存在或教师不是辅导员角色时抛业务异常 */
    void assignCounselor(Long id, Long counselorId);

    /** 新增（编码查重 + 学院/专业存在性 + 一致性校验），返回新班级 ID */
    Long create(EduClassCreate dto);

    /** 编辑（classCode 不可改；collegeId/majorId 可改，同样过一致性校验） */
    void update(Long id, EduClassCreate dto);

    /** 解除班级当前绑定的辅导员；重复解绑保持幂等。 */
    void unbindCounselor(Long id);

    /** 逻辑删除 */
    void delete(Long id);

    /** 彻底删除（三模块口径统一：直接物理删除，前端弹窗二次确认兜底） */
    void deleteHard(Long id);

    // ===== 第 10 课作业 4：Excel 导入导出 =====

    /** 批量导入：读 Excel 逐行建档（逐行独立事务，坏行不影响好行），返回统计与错误明细 */
    EduClassImportResult importExcel(InputStream inputStream);

    /** 导入前校验（dry-run）：只体检不建档，返回校验结果（错误行可回写成 Excel 报告） */
    EduClassImportResult checkImport(InputStream inputStream);

    /** 导出数据准备：按查询条件转换成导出行模型（班级无数据权限，不需要 applyScope） */
    List<EduClassExport> buildExportRows(EduClassQuery query);

    /** 某辅导员所带班级的 ID 列表（第 12 课加：请假审批"本班"数据权限用） */
    List<Long> findClassIdsByCounselorId(Long counselorId);

    /**
     * 辅导员的班级数据范围（第 36 课：7 个模块曾各抄一份 classScopeOrNone 并已出现漂移，统一收敛到这里）。
     *
     * 没带班时返回 {@code [-1]} 而**不是空列表**——XML 里 {@code <if test="classIds.size() > 0">}
     * 遇空列表会跳过整段过滤，"空范围"就变成了"全范围"（docs/04 踩坑 #22/#28）。
     *
     * @param counselorId 辅导员的 sys_user.id
     * @return 所带班级 ID 列表；没带班返回 [-1]（恒不匹配）
     */
    List<Long> findClassIdsOrNone(Long counselorId);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的班级管理记录 */
    PageResult<EduClass> recycleEduClassPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreEduClass(Long id);

}
