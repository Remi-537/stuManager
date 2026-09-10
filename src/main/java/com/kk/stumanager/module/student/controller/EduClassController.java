package com.kk.stumanager.module.student.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.student.dto.EduClassCreate;
import com.kk.stumanager.module.student.dto.EduClassImport;
import com.kk.stumanager.module.student.dto.EduClassImportResult;
import com.kk.stumanager.module.student.dto.EduClassQuery;
import com.kk.stumanager.module.student.service.EduClassService;
import com.kk.stumanager.module.student.vo.EduClassExport;
import com.kk.stumanager.module.student.vo.EduClassVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 系统维护/班级管理
 *
 * @module 学工管理系统
 *
 * <p>班级分页查询、详情、新增、修改、软删除、彻底删除。三级组织（学院→专业→班级）的最后一环。</p>
 *
 * <p>另含 Excel 批量导入、导入前校验（dry-run，直接下载校验报告）、导入模板下载、班级导出，以及下拉选项接口。</p>
 */
@Slf4j
@RestController
@RequestMapping("/edu/class")
public class EduClassController {

    private final EduClassService eduClassService;

    public EduClassController(EduClassService eduClassService) {
        this.eduClassService = eduClassService;
    }

    /**
     * 班级下拉选项（登录即可，供业务页面筛选/表单使用）
     *
     * 权限要求：仅需登录。**不要用 system:class:list 替代**——业务角色没有该菜单权限，
     * 业务页调分页接口会弹"无权限"（第 29 课整改：学生/辅导员/书记/院长打开学生管理报错即此因）。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体；分页固定取前 500 条，但 Service 分页上限收敛为 100）。
     *
     * @return 统一返回体，data 为班级列表（含学院/专业名，最多 100 条——传 500 被 Service 分页上限收敛，元素为 {@code EduClassVO}）
     * @apiNote GET /edu/class/options（需登录）
     */
    @SaCheckLogin
    @GetMapping("/options")
    public Result<List<EduClassVO>> options(HttpServletRequest request) {
        log.info("用户[{}] 请求[班级下拉选项], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        EduClassQuery query = new EduClassQuery();
        query.setPageNum(1);
        query.setPageSize(500);
        return Result.success(eduClassService.page(query).getRecords());
    }

    /**
     * 分页查询班级
     *
     * 权限要求：需登录且拥有 system:class:list 权限。
     *
     * @param query 分页查询条件（所有字段可空）：keyword 班级编码/名称模糊匹配；collegeId 所属学院 ID；
     *              majorId 所属专业 ID；grade 年级（如 2024）；pageNum 页码（默认 1）；
     *              pageSize 每页条数（默认 10）；deleted 删除状态（0正常 1已删除，
     *              但 Service 恒定按 0 查询、传 1 无效——本模块暂无回收站视图）
     * @return 统一返回体，data 为分页结果：total 总条数 + records {@code EduClassVO} 列表（含 collegeName、majorName，三表联查带出）
     * @apiNote GET /edu/class/page?collegeId=1&majorId=1&grade=2024（需登录且拥有 system:class:list 权限）
     */
    @SaCheckPermission("system:class:list")
    @GetMapping("/page")
    public Result<PageResult<EduClassVO>> page(@ModelAttribute EduClassQuery query, HttpServletRequest request) {
        // 操作日志：谁（登录ID）+ 做什么 + 从哪来（IP）；{} 是 SLF4J 占位符，避免字符串拼接
        log.info("用户[{}] 请求[分页查询班级 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // @ModelAttribute 自动把 query 参数绑定成对象；Controller 只转发，业务全在 Service
        return Result.success(eduClassService.page(query));
    }

    /**
     * 按 ID 查询班级
     *
     * 权限要求：需登录且拥有 system:class:list 权限。
     *
     * @param id 班级 ID（路径参数，必须为正整数）
     * @return 统一返回体，data 为 {@code EduClassVO}（含学院名 collegeName + 专业名 majorName）；不存在时 code=404
     * @apiNote GET /edu/class/{id}（需登录且拥有 system:class:list 权限）
     */
    @SaCheckPermission("system:class:list")
    @GetMapping("/{id}")
    public Result<EduClassVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询班级详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // Service 自带 404 兜底，这里直接包装成统一返回体
        return Result.success(eduClassService.findById(id));
    }

    /**
     * 新增班级
     *
     * 权限要求：需登录且拥有 system:class:add 权限。
     *
     * @param dto 班级入参（JSON，字段详见 {@code EduClassCreate}）：classCode 编码（必填，2~20 位，全局唯一）；
     *            className 名称（必填，≤50 字）；grade 年级（必填，4~10 字符，如 2024）；
     *            collegeId 学院 ID（必填）；majorId 专业 ID（必填，必须属于该学院）；
     *            counselorId 辅导员用户 ID（可空）；sort 排序（可空，默认 0）；status 状态（0正常 1停用，默认 0）
     * @return 统一返回体，data 为新班级 ID；编码重复/学院或专业不存在/专业不属于学院时 code=400
     * @apiNote POST /edu/class（需登录且拥有 system:class:add 权限）
     */
    @SaCheckPermission("system:class:add")
    @OperationLog(module = "班级管理", action = "新增班级")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid EduClassCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增班级 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getClassCode(), IPUtils.getClientIp(request));
        // @Valid 触发 DTO 上的校验注解（@NotBlank 等），失败由全局异常处理器转 400
        return Result.success(eduClassService.create(dto));
    }

    /**
     * 修改班级
     *
     * 权限要求：需登录且拥有 system:class:update 权限。班级编码不可修改，可调整学院/专业/年级。
     *
     * @param id  班级 ID（路径参数，必须为正整数）
     * @param dto 班级入参（JSON，字段同新增）：classCode 编码仅作占位、不生效；
     *            className/grade/collegeId/majorId（必填）与 counselorId/sort/status（可空）按需覆盖
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /edu/class/{id}（需登录且拥有 system:class:update 权限）
     */
    @SaCheckPermission("system:class:update")
    @OperationLog(module = "班级管理", action = "修改班级")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid EduClassCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改班级 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // 修改类接口不返回数据，用 Result<Void> 表示「无业务数据」
        eduClassService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除班级（软删除）
     *
     * 权限要求：需登录且拥有 system:class:delete 权限。班级下存在未删除的学生时 code=400（返回学生名单）。
     *
     * @param id 班级 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /edu/class/{id}（需登录且拥有 system:class:delete 权限）
     */
    @SaCheckPermission("system:class:delete")
    @OperationLog(module = "班级管理", action = "删除班级")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除班级 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduClassService.delete(id);
        return Result.success();
    }

    /**
     * 彻底删除班级（物理删除）
     *
     * 权限要求：需登录且拥有 system:class:delete 权限。操作不可恢复，前端需弹窗二次确认。
     *
     * @param id 班级 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /edu/class/{id}/hard（需登录且拥有 system:class:delete 权限）
     */
    @SaCheckPermission("system:class:delete")
    @OperationLog(module = "班级管理", action = "彻底删除班级")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除班级 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduClassService.deleteHard(id);
        return Result.success();
    }

    // ===== 第 10 课作业 4：Excel 导入导出 =====

    /**
     * 批量导入班级（Excel）
     *
     * 权限要求：需登录且拥有 system:class:add 权限。逐行容错：坏行不影响好行，返回逐行错误明细。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB（spring.servlet.multipart.max-file-size）；表头与列含义见
     *             「下载导入模板」接口；逐行容错，坏行不影响好行
     * @return 统一返回体，data 为 {@code EduClassImportResult}（total 总行数 / success 成功行数 /
     *         fail 失败行数 / errors 逐行错误明细：rowNum、classCode、reason）
     * @apiNote POST /edu/class/import（需登录且拥有 system:class:add 权限）
     */
    @SaCheckPermission("system:class:add")
    @OperationLog(module = "班级管理", action = "批量导入")
    @PostMapping("/import")
    public Result<EduClassImportResult> importExcel(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[批量导入班级 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        // 只把「字节流」交给 Service（分层边界：Service 不认识 MultipartFile，只认 InputStream）
        return Result.success(eduClassService.importExcel(file.getInputStream()));
    }

    /**
     * 导入前校验（dry-run）：不建档，返回「导入校验报告.xlsx」下载
     *
     * 权限要求：需登录且拥有 system:class:add 权限。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB；只校验不建档，校验规则与正式导入完全一致
     * @return 无统一返回体（方法返回 void）：Excel 文件流直接写入 HttpServletResponse，
     *         无 data 字段，data 恒为 null；文件名「导入校验报告.xlsx」
     * @apiNote POST /edu/class/import/check（需登录且拥有 system:class:add 权限）
     */
    @SaCheckPermission("system:class:add")
    @PostMapping("/import/check")
    public void checkImport(@RequestParam("file") MultipartFile file, HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[班级导入前校验 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        EduClassImportResult result = eduClassService.checkImport(file.getInputStream());
        List<EduClassImportResult.ImportError> errors = result.getErrors();
        if (errors.isEmpty()) {
            // 全部通过：报告里放一行提示（借用 ImportError 的行号/编码/原因三列表达）
            EduClassImportResult.ImportError ok = new EduClassImportResult.ImportError();
            ok.setRowNum(0);
            ok.setClassCode("-");
            ok.setReason("全部校验通过（共 " + result.getTotal() + " 行）");
            errors = List.of(ok);
        }
        // 响应头 + 文件名（与导出同一套 RFC 5987 中文文件名写法）
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("导入校验报告.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        // 错误明细直接写进响应流（ImportError 上的 @ExcelProperty 定义了表头）
        EasyExcel.write(response.getOutputStream(), EduClassImportResult.ImportError.class).sheet("校验报告").doWrite(errors);
    }

    /**
     * 下载导入模板
     *
     * 权限要求：需登录且拥有 system:class:add 权限。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体）。
     *
     * @return 无统一返回体（方法返回 void）：Excel 文件流直接写入 HttpServletResponse，
     *         无 data 字段，data 恒为 null；文件名「班级导入模板.xlsx」
     * @apiNote GET /edu/class/import-template（需登录且拥有 system:class:add 权限）
     */
    @SaCheckPermission("system:class:add")
    @GetMapping("/import-template")
    public void downloadTemplate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[下载班级导入模板], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        // 一行示例数据：用户照着这行的格式填（学院编码 CS=计算机学院、专业编码 SE=软件工程）
        EduClassImport sample = new EduClassImport();
        sample.setClassCode("SE2401");
        sample.setClassName("2024级软件工程1班");
        sample.setGrade("2024");
        sample.setCollegeCode("CS");
        sample.setMajorCode("SE");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("班级导入模板.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        EasyExcel.write(response.getOutputStream(), EduClassImport.class).sheet("班级导入").doWrite(List.of(sample));
    }

    /**
     * 导出班级（Excel 文件下载）
     *
     * 权限要求：需登录且拥有 system:class:list 权限。班级无数据权限（不做范围过滤）。
     *
     * @param query 导出筛选条件（所有字段可空）：keyword 班级编码/名称模糊匹配；collegeId 所属学院 ID；
     *              majorId 所属专业 ID；grade 年级（如 2024）；忽略 pageNum/pageSize，按条件全量导出
     * @return 无统一返回体（方法返回 void）：Excel 文件流直接写入 HttpServletResponse，
     *         无 data 字段，data 恒为 null；文件名「班级信息.xlsx」
     * @apiNote GET /edu/class/export?collegeId=1（需登录且拥有 system:class:list 权限）
     */
    @SaCheckPermission("system:class:list")
    @GetMapping("/export")
    public void export(@ModelAttribute EduClassQuery query, HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出班级 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // 文件下载直接写响应流，方法返回类型是 void（不是 Result）
        List<EduClassExport> rows = eduClassService.buildExportRows(query);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("班级信息.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        EasyExcel.write(response.getOutputStream(), EduClassExport.class).sheet("班级信息").doWrite(rows);
    }
}
