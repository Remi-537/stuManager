package com.kk.stumanager.modules.student.service.impl;

import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduClassImport;
import com.kk.stumanager.modules.student.dto.EduClassImportResult;
import com.kk.stumanager.modules.student.dto.EduClassQuery;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.entity.EduMajor;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.mapper.StuStudentMapper;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.vo.EduClassExport;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 班级业务实现（手写 SQL 风格）。
 *
 * 设计约束：① 一致性校验（专业必须属于学院）；② 三表 JOIN。
 * 增补：① 辅导员字段（counselor_id，数据权限「本班」的来源）；② 删除前检查学生引用（第三环闸门）。
 */
@Slf4j
@Service
public class EduClassServiceImpl implements EduClassService {

    private final EduClassMapper eduClassMapper;
    private final EduCollegeMapper eduCollegeMapper;   // 学院存在性校验
    private final EduMajorMapper eduMajorMapper;       // 专业存在性 + 一致性校验
    private final StuStudentMapper stuStudentMapper;   // 删除班级前检查学生引用
    private final SysUserService sysUserService;       // 辅导员存在性校验（跨模块只走 Service 接口）

    /**
     * 自注入的【代理对象】（作业 4 骨架已代建）：导入监听器要跨对象调用 create() 才能让
     * @Transactional 生效，而 this 是原始对象、会绕过代理。@Lazy 打破构造阶段的自引用循环。
     */
    @Lazy
    @Autowired
    private EduClassService eduClassService;

    public EduClassServiceImpl(EduClassMapper eduClassMapper,
                               EduCollegeMapper eduCollegeMapper,
                               EduMajorMapper eduMajorMapper,
                               StuStudentMapper stuStudentMapper,
                               SysUserService sysUserService) {
        this.eduClassMapper = eduClassMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.stuStudentMapper = stuStudentMapper;
        this.sysUserService = sysUserService;
    }

    @Override
    public PageResult<EduClassVO> page(EduClassQuery query) {
        // ① 分页参数兜底：页码/页大小为空或小于 1 时给默认值（前端不传也能用）
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        // ② 默认只查未删除的数据（软删的班级不进普通列表）
        query.setDeleted(0);
        // ③ 算偏移量：第 2 页从第 10 条开始；(long) 强转防止两个 int 相乘溢出
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ④ 先查总数再查当前页：total 给前端分页条用，records 给表格用
        long total = eduClassMapper.findCountByQuery(query);
        List<EduClassVO> list = eduClassMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public List<EduClassVO> listOptions() {
        // 下拉专用（只做转发，不引入分页）：走不分页的 findAllOptions，查全部未删除班级。
        // 不复用 page()——page() 会把 pageSize 收敛到 100（架构文档 9.2），全校班级超 100 时下拉会静默丢数据。
        return eduClassMapper.findAllOptions();
    }

    @Override
    public EduClassVO findById(Long id) {
        // XML 里是联查（学院+专业+辅导员）后按主键查（只查未删除），查不到返回 null
        EduClassVO vo = eduClassMapper.findById(id);
        // 查不到 → 抛业务异常，由全局异常处理器统一转成 {code:404}（不让上层去猜 null 的含义）
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        return vo;
    }

    @Override
    public EduClass findActiveByCode(String classCode) {
        return eduClassMapper.findActiveByCode(classCode);
    }

    @Override
    @Transactional
    public void assignCounselor(Long id, Long counselorId) {
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null || Integer.valueOf(1).equals(eduClass.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        validateCounselor(counselorId);
        eduClassMapper.updateCounselorById(id, counselorId);
    }

    @Override
    public List<Long> findClassIdsByCounselorId(Long counselorId) {
        // 跨模块面门（加）：leave 审批模块按"辅导员 → 所带班级"拼数据范围。只做转发。
        return eduClassMapper.findIdsByCounselorId(counselorId);
    }

    /** 没带班 → [-1]（恒不匹配），绝不返回空列表（空列表会让 XML 的 size()>0 判断跳过整段过滤） */
    @Override
    public List<Long> findClassIdsOrNone(Long counselorId) {
        List<Long> classIds = eduClassMapper.findIdsByCounselorId(counselorId);
        return classIds == null || classIds.isEmpty() ? List.of(-1L) : classIds;
    }

    @Override
    @Transactional
    public Long create(EduClassCreate dto) {
        // ④.5 编码解析（作业 4 骨架已代建）：Excel 导入按「学院编码+专业编码」找 id，前端按 id 找，两种入参都支持。
        //      只解析未删除记录，避免同码历史记录干扰父级定位。
        if (dto.getCollegeId() == null && dto.getCollegeCode() != null) {
            EduCollege byCode = eduCollegeMapper.findActiveByCode(dto.getCollegeCode().trim());
            if (byCode == null || byCode.getDeleted() == 1) {
                throw new BusinessException("学院不存在: " + dto.getCollegeCode());
            }
            dto.setCollegeId(byCode.getId());
        }
        if (dto.getMajorId() == null && dto.getMajorCode() != null) {
            EduMajor byCode = eduMajorMapper.findActiveByCode(dto.getMajorCode().trim());
            if (byCode == null || byCode.getDeleted() == 1) {
                throw new BusinessException("专业不存在: " + dto.getMajorCode());
            }
            dto.setMajorId(byCode.getId());
        }
        // 仅未删除记录占码；数据库唯一键兜住预检与插入之间的竞态。
        EduClass conflict = eduClassMapper.findActiveByCode(dto.getClassCode());
        if (conflict != null) {
            throw codeConflict(dto.getClassCode(), conflict, false);
        }
        // ② 学院存在性校验（逻辑外键的应用层校验：数据库没建物理外键，靠代码保证引用有效）
        if (eduCollegeMapper.findById(dto.getCollegeId()) == null) {
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        // ③ 专业存在性校验：用 findByIdAny 拿到专业实体，下一步还要读它的 collegeId。
        //    注意：必须排除已软删的专业（findByIdAny 不过滤 deleted，要再查 deleted 标记）
        EduMajor major = eduMajorMapper.findByIdAny(dto.getMajorId());
        if (major == null || major.getDeleted() == 1) {
            throw new BusinessException("所属专业不存在: majorId=" + dto.getMajorId());
        }
        // ④ 一致性校验：专业必须属于所选学院。
        //    Long 是对象，比较值必须用 equals（== 比的是对象地址，大数值时必边界场景）
        if (!major.getCollegeId().equals(dto.getCollegeId())) {
            throw new BusinessException("所选专业不属于该学院");
        }
        // ⑤ 辅导员校验（整改 #10：抽公共方法，新增/编辑同一套规则——存在性 + 辅导员角色）
        validateCounselor(dto.getCounselorId());
        // ⑥ 组装实体：new 一个空对象逐个 set，数据库列一个都不漏
        EduClass eduClass = new EduClass();
        eduClass.setClassCode(dto.getClassCode());
        eduClass.setClassName(dto.getClassName());
        eduClass.setGrade(dto.getGrade());
        eduClass.setCollegeId(dto.getCollegeId());
        eduClass.setMajorId(dto.getMajorId());
        eduClass.setCounselorId(dto.getCounselorId());
        // sort/status 是可选字段：没传就默认 0（三元表达式防空）
        eduClass.setSort(dto.getSort() == null ? 0 : dto.getSort());
        eduClass.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        eduClass.setCreateTime(LocalDateTime.now());   // 创建时间由后端生成，不信任前端
        // ⑦ 落库：XML 里 useGeneratedKeys 会把自增主键回填到 eduClass.id
        try {
            eduClassMapper.insert(eduClass);
        } catch (DuplicateKeyException e) {
            throw codeConflict(dto.getClassCode(),
                    eduClassMapper.findActiveByCodeForShare(dto.getClassCode()), false);
        }
        return eduClass.getId();
    }

    @Override
    public void update(Long id, EduClassCreate dto) {
        // ① 用 findByIdAny（不过滤 deleted）拿到实体——「基于查出来的实体改造」，
        //    只覆盖要改的字段，避免把 NOT NULL 列写坏（边界场景 11）
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        // 不存在或已被软删 → 404
        if (eduClass == null || eduClass.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        // ② 校验与新增完全一致：学院存在 → 专业存在 → 专业属于学院
        if (eduCollegeMapper.findById(dto.getCollegeId()) == null) {
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        EduMajor major = eduMajorMapper.findByIdAny(dto.getMajorId());
        if (major == null || major.getDeleted() == 1) {
            throw new BusinessException("所属专业不存在: majorId=" + dto.getMajorId());
        }
        if (!major.getCollegeId().equals(dto.getCollegeId())) {
            throw new BusinessException("所选专业不属于该学院");
        }
        // ③ 辅导员校验（整改 #10：编辑与新增同一套规则——目标用户必须存在且具有辅导员角色）
        validateCounselor(dto.getCounselorId());
        // ④ 只覆盖允许修改的字段；classCode 是业务引用键，故意不 set（编辑契约：编码不可变）
        eduClass.setClassName(dto.getClassName());
        eduClass.setGrade(dto.getGrade());
        eduClass.setCollegeId(dto.getCollegeId());
        eduClass.setMajorId(dto.getMajorId());
        eduClass.setCounselorId(dto.getCounselorId());
        eduClass.setSort(dto.getSort());
        eduClass.setStatus(dto.getStatus());
        // ⑤ 动态 UPDATE：XML 的 <set> 会跳过 null 字段，保持数据库原值不变
        eduClassMapper.update(eduClass);
    }

    @Override
    @Transactional
    public void unbindCounselor(Long id) {
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null || eduClass.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        // 独立 SQL 明确写入 NULL；未绑定时重复调用也按成功处理。
        eduClassMapper.clearCounselorById(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // ① 软删前先确认行存在且未被删（重复删除 → 404 而不是静默成功）
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null || eduClass.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        // ② 第三环闸门：班级下存在未删除的学生时拒绝，并把名单提示给用户。
        //    设计决策（答「删班级学生怎么办」）：不级联删除学生档案（有审计价值）、
        //    不置空 class_id（破坏数据完整性）——只能阻止删除；学生先转班/毕业/退学，班级才允许删。
        List<String> studentNames = stuStudentMapper.findStudentNamesByClassId(id);
        if (!studentNames.isEmpty()) {
            throw new BusinessException("该班级下存在 " + studentNames.size() + " 名学生："
                    + preview(studentNames) + "，请先转班或处理后再删除");
        }
        // ③ 软删只是 UPDATE deleted=1，数据还在库里（可恢复，符合审计要求）
        eduClassMapper.softDeleteById(id);
    }

    @Override
    @Transactional
    public void deleteHard(Long id) {
        // ① 物理删除前先确认行存在（不管删除状态，已软删的也允许彻底删除）
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        // ② 第三环闸门：同 delete，有学生禁止删
        List<String> studentNames = stuStudentMapper.findStudentNamesByClassId(id);
        if (!studentNames.isEmpty()) {
            throw new BusinessException("该班级下存在 " + studentNames.size() + " 名学生："
                    + preview(studentNames) + "，请先转班或处理后再删除");
        }
        // ③ 物理 DELETE，不可恢复；口径与学院/专业统一：风险由前端弹窗二次确认兜底
        eduClassMapper.hardDeleteById(id);
    }

    /** 名单预览：最多显示 5 个名称，超出部分用「等」省略 */
    private static String preview(List<String> names) {
        String joined = names.stream().limit(5).collect(Collectors.joining("、"));
        return names.size() > 5 ? joined + " 等" : joined;
    }

    /**
     * 辅导员校验（整改 #10：新增/编辑共用）：
     * ① 存在性——目标用户必须存在（跨模块调用 system 的 Service，模块间只走接口）；
     * ② 身份——必须具有 counselor 角色，防把学生/书记/管理员误设为辅导员（数据权限「本班」的来源）。
     */
    private void validateCounselor(Long counselorId) {
        if (counselorId == null) return;   // 未指定辅导员：跳过（解除辅导员的清空能力见整改 #11）
        try {
            sysUserService.findById(counselorId);   // 查不到会抛 404，翻译成业务话术
        } catch (BusinessException e) {
            throw new BusinessException("辅导员不存在: counselorId=" + counselorId);
        }
        if (!sysUserService.findRoleCodes(counselorId).contains("counselor")) {
            throw new BusinessException("该用户不是辅导员");
        }
    }

    // ===== 作业 4：Excel 导入导出 =====

    @Override
    public EduClassImportResult importExcel(InputStream inputStream) {
        //  本方法【故意不加 @Transactional】：批量导入要「逐行容错」——
        // 每行的建档在监听器里走 create()（自带 @Transactional），一行一个事务、一行一提交。
        EduClassImportListener listener = new EduClassImportListener(eduClassService, eduClassMapper, eduCollegeMapper, eduMajorMapper, false);
        try {
            // EasyExcel 链式 API：读哪个流 → 每行装进哪个行模型 → 交给哪个监听器
            EasyExcel.read(inputStream, EduClassImport.class, listener)
                    .sheet()          // 默认读第一个 sheet
                    .headRowNumber(1) // 第 1 行是表头，数据从第 2 行开始
                    .doRead();        // 内部逐行回调 listener.invoke
        } catch (Exception e) {
            // Excel 损坏/格式不对会抛底层异常——翻译成业务话术，堆栈只进日志
            log.error("Excel 读取失败", e);
            throw new BusinessException("Excel 读取失败，请检查文件格式");
        }
        EduClassImportResult result = listener.getResult();
        // 0 行守卫：空文件/格式不对的文件 EasyExcel 不会抛异常，只会静默解析出 0 行
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        result.setMode("IMPORT");
        result.setCommitted(true);
        result.setPartialSuccess(result.getSuccess() > 0 && result.getFail() > 0);
        return result;
    }

    @Override
    public EduClassImportResult checkImport(InputStream inputStream) {
        // dry-run 校验：与正式导入同一套监听器、同一套校验规则，只是不落库（导入前先"体检"）
        EduClassImportListener listener = new EduClassImportListener(eduClassService, eduClassMapper, eduCollegeMapper, eduMajorMapper, true);
        try {
            EasyExcel.read(inputStream, EduClassImport.class, listener).sheet().headRowNumber(1).doRead();
        } catch (Exception e) {
            log.error("Excel 校验失败", e);
            throw new BusinessException("Excel 读取失败，请检查文件格式");
        }
        EduClassImportResult result = listener.getResult();
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        result.setMode("CHECK");
        result.setCommitted(false);
        result.setPartialSuccess(false);
        return result;
    }

    @Override
    public List<EduClassExport> buildExportRows(EduClassQuery query) {
        // 与学生的差异：班级没有数据权限，【不需要 applyScope】；导出是全量，不分页
        query.setDeleted(0);
        query.setPageNum(null);   // 清空分页参数 → XML 不拼 LIMIT → 查全部
        query.setPageSize(null);
        query.setOffset(null);
        List<EduClassVO> list = eduClassMapper.findByQuery(query);
        // VO → 导出行模型：这一步做「编码 → 文案」翻译（状态 0/1 → 正常/停用）
        return list.stream().map(this::toExportRow).toList();
    }

    /** VO → 导出行：翻译编码为中文文案（Excel 是给人看的） */
    private EduClassExport toExportRow(EduClassVO vo) {
        EduClassExport row = new EduClassExport();
        row.setClassCode(vo.getClassCode());
        row.setClassName(vo.getClassName());
        row.setGrade(vo.getGrade());
        row.setCollegeName(vo.getCollegeName());
        row.setMajorName(vo.getMajorName());
        row.setCounselorName(vo.getCounselorName());   // VO 里 JOIN 已带出，直接拷
        row.setStatusText(statusText(vo.getStatus()));
        row.setSort(vo.getSort());
        return row;
    }

    /** 状态编码 → 文案：0 正常 / 1 停用（switch 表达式：箭头 + 直接返回值，不需要 break） */
    private static String statusText(Integer status) {
        if (status == null) return "正常";
        return switch (status) {
            case 1 -> "停用";
            default -> "正常";
        };
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<EduClass> recycleEduClassPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = eduClassMapper.countRecycle();
        List<EduClass> records = eduClassMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreEduClass(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        EduClass record = eduClassMapper.findByIdAny(id);
        if (record == null || !Integer.valueOf(1).equals(record.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        EduClass conflict = eduClassMapper.findActiveByCode(record.getClassCode());
        if (conflict != null) {
            throw codeConflict(record.getClassCode(), conflict, true);
        }
        // CAS 与唯一键都必须成功；并发新建或恢复占码也返回业务 400。
        try {
            if (eduClassMapper.restoreById(id) == 0) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
            }
        } catch (DuplicateKeyException e) {
            throw codeConflict(record.getClassCode(),
                    eduClassMapper.findActiveByCodeForShare(record.getClassCode()), true);
        }
    }


    /** 冲突提示包含占用者；极端并发下占用者已消失时提示刷新重试。 */
    private BusinessException codeConflict(String code, EduClass conflict, boolean restoring) {
        String owner = conflict == null ? "其他班级" : "班级「" + conflict.getClassName()
                + "」(id=" + conflict.getId() + ")";
        String message = "编码 " + code + " 已被" + owner + "占用";
        message += restoring ? "，请先删除占用记录再恢复，或保留新记录" : "，请更换编码或刷新后重试";
        return new BusinessException(ErrorCode.BAD_REQUEST, message);
    }

}
