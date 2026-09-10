package com.kk.stumanager.module.student.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.student.dto.StuStudentCreate;
import com.kk.stumanager.module.student.dto.StuStudentImport;
import com.kk.stumanager.module.student.dto.StuStudentImportResult;
import com.kk.stumanager.module.student.dto.StuStudentQuery;
import com.kk.stumanager.module.student.service.StuStudentService;
import com.kk.stumanager.module.student.vo.StuStudentExport;
import com.kk.stumanager.module.student.vo.StuStudentVO;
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
 * 学生信息/学生档案
 *
 * @module 学工管理系统
 *
 * <p>学生分页查询（按角色自动附加数据范围）、详情（越权 403）、建档（跨模块事务双写）、编辑、软删/硬删。</p>
 *
 * <p>另含 Excel 批量导入、导入前校验（dry-run，直接下载校验报告）、导入模板下载、花名册导出。</p>
 */
@Slf4j
@RestController
@RequestMapping("/student")
public class StuStudentController {

    private final StuStudentService stuStudentService;

    public StuStudentController(StuStudentService stuStudentService) {
        this.stuStudentService = stuStudentService;
    }

    /**
     * 分页查询学生
     *
     * 权限要求：需登录且拥有 system:student:list 权限。
     * 数据范围：dean/书记本院 / 辅导员本班 / 学生本人（Service 层自动过滤）。
     *
     * @param query 分页查询条件（所有字段可空）：keyword 姓名/学号/账号模糊匹配；classId 班级 ID；
     *              filterCollegeId 学院筛选、filterClassId 班级筛选（前端筛选推荐用这两个，不会被数据权限覆盖）；
     *              status 学籍状态（0在读 1休学 2退学 3毕业 4入伍保留学籍）；pageNum 页码（默认 1）；
     *              pageSize 每页条数（默认 10）；deleted 删除状态（Service 恒定按 0 查询、传 1 无效——本模块暂无回收站视图）；
     *              collegeId/userId/classIds/offset 为数据权限与内部分页字段，前端无需传（Service 自动填充）
     * @return 统一返回体，data 为分页结果（total 总条数 + records {@code StuStudentVO} 列表，
     *         含账号与学院/专业/班级链信息，身份证号已脱敏）
     * @apiNote GET /student/page?classId=1&keyword=张（需登录且拥有 system:student:list 权限）
     */
    @SaCheckPermission("system:student:list")
    @GetMapping("/page")
    public Result<PageResult<StuStudentVO>> page(@ModelAttribute StuStudentQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询学生 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.page(query));
    }

    /**
     * 按 ID 查询学生详情
     *
     * 权限要求：需登录且拥有 system:student:list 权限。越权访问（学生查别人）时 code=403。
     *
     * @param id 学生档案 ID（路径参数，必须为正整数）
     * @return 统一返回体，data 为 {@code StuStudentVO}（含账号与班级链信息，身份证已脱敏）；不存在时 code=404
     * @apiNote GET /student/{id}（需登录且拥有 system:student:list 权限；数据范围同分页）
     */
    @SaCheckPermission("system:student:list")
    @GetMapping("/{id}")
    public Result<StuStudentVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询学生详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.findById(id));
    }

    /**
     * 建档（新增学生：自动创建登录账号 + 学生角色 + 档案）
     *
     * 权限要求：需登录且拥有 system:student:add 权限。
     *
     * @param dto 建档入参（JSON，字段详见 {@code StuStudentCreate}）：studentNo 学号（必填，3~50 位，
     *            同时作为登录账号 username，初始密码 123456）；name 姓名（必填，≤50 字）；
     *            gender 性别（0未知 1男 2女，默认 0）；classId 班级 ID（可空，空=未分班）；
     *            classCode 班级编码（可空，与 classId 二选一，classId 优先）；status 学籍状态（0~4，默认 0）；
     *            其余 birthDate/idCard/phone/nativePlace/enrollYear/dormBuilding/dormRoom 均可空
     * @return 统一返回体，data 为新档案 ID；学号重复/班级不存在时 code=400
     * @apiNote POST /student（需登录且拥有 system:student:add 权限）
     */
    @SaCheckPermission("system:student:add")
    @OperationLog(module = "学生档案", action = "建档")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid StuStudentCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[建档 学号={}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getStudentNo(), IPUtils.getClientIp(request));
        return Result.success(stuStudentService.create(dto));
    }

    /**
     * 编辑学生档案
     *
     * 权限要求：需登录且拥有 system:student:update 权限。学号/账号不可修改，class_id 可改（转班）。越权时 code=403。
     *
     * @param id  学生档案 ID（路径参数，必须为正整数）
     * @param dto 编辑入参（JSON，字段同建档 {@code StuStudentCreate}）：studentNo 学号仅作占位、不生效；
     *            classId 可改（转班）；status/gender/phone 等其余字段按需覆盖
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /student/{id}（需登录且拥有 system:student:update 权限；数据范围同分页）
     */
    @SaCheckPermission("system:student:update")
    @OperationLog(module = "学生档案", action = "编辑学生")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid StuStudentCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除学生（软删除）
     *
     * 权限要求：需登录且拥有 system:student:delete 权限。越权时 code=403。
     *
     * @param id 学生档案 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /student/{id}（需登录且拥有 system:student:delete 权限；数据范围同分页）
     */
    @SaCheckPermission("system:student:delete")
    @OperationLog(module = "学生档案", action = "删除学生")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.delete(id);
        return Result.success();
    }

    /**
     * 彻底删除学生（物理删除）
     *
     * 权限要求：需登录且拥有 system:student:delete 权限。操作不可恢复，前端需弹窗二次确认。越权时 code=403。
     * 说明：只删除档案；登录账号（sys_user）生命周期独立，需在用户管理里另行删除。
     *
     * @param id 学生档案 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /student/{id}/hard（需登录且拥有 system:student:delete 权限；数据范围同分页）
     */
    @SaCheckPermission("system:student:delete")
    @OperationLog(module = "学生档案", action = "彻底删除学生")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.deleteHard(id);
        return Result.success();
    }

    // ===== 第 10 课：Excel 导入导出 =====

    /**
     * 批量导入学生（Excel）
     *
     * 权限要求：需登录且拥有 system:student:add 权限。逐行容错：坏行不影响好行，返回逐行错误明细。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB（spring.servlet.multipart.max-file-size）；表头与列含义见
     *             「下载导入模板」接口；逐行容错，坏行不影响好行
     * @return 统一返回体，data 为 {@code StuStudentImportResult}（total 总行数 / success 成功行数 /
     *         fail 失败行数 / errors 逐行错误明细：rowNum、studentNo、reason）
     * @apiNote POST /student/import（需登录且拥有 system:student:add 权限）
     */
    @SaCheckPermission("system:student:add")
    @OperationLog(module = "学生档案", action = "批量导入")
    @PostMapping("/import")
    public Result<StuStudentImportResult> importExcel(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[批量导入学生 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        // 只把「字节流」交给 Service（分层边界：Service 不认识 MultipartFile，只认 InputStream）
        return Result.success(stuStudentService.importExcel(file.getInputStream()));
    }

    /**
     * 导入前校验（dry-run，第 10.5 课）：不建档，返回「导入校验报告.xlsx」下载
     *
     * 权限要求：需登录且拥有 system:student:add 权限。
     * 报告内容：有错误时每行 = 行号/学号/失败原因；全部通过时单行"全部校验通过（共 N 行）"。
     * 用法：先校验拿报告 → 照报告改 Excel → 再正式 POST /import。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB；只校验不建档，校验规则与正式导入完全一致
     * @return 无统一返回体（方法返回 void）：Excel 文件流直接写入 HttpServletResponse，
     *         无 data 字段，data 恒为 null；文件名「导入校验报告.xlsx」
     * @apiNote POST /student/import/check（需登录且拥有 system:student:add 权限）
     */
    @SaCheckPermission("system:student:add")
    @PostMapping("/import/check")
    public void checkImport(@RequestParam("file") MultipartFile file, HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导入前校验 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        StuStudentImportResult result = stuStudentService.checkImport(file.getInputStream());
        List<StuStudentImportResult.ImportError> errors = result.getErrors();
        if (errors.isEmpty()) {
            // 全部通过：报告里放一行提示（借用 ImportError 的行号/学号/原因三列表达）
            StuStudentImportResult.ImportError ok = new StuStudentImportResult.ImportError();
            ok.setRowNum(0);
            ok.setStudentNo("-");
            ok.setReason("全部校验通过（共 " + result.getTotal() + " 行）");
            errors = List.of(ok);
        }
        // 响应头 + 文件名（与导出同一套 RFC 5987 中文文件名写法）
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("导入校验报告.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        // 错误明细直接写进响应流（ImportError 上的 @ExcelProperty 定义了表头）
        EasyExcel.write(response.getOutputStream(), StuStudentImportResult.ImportError.class).sheet("校验报告").doWrite(errors);
    }

    /**
     * 下载导入模板（第 10.5 课）：表头 + 一行示例数据，用户照着填
     *
     * 权限要求：需登录且拥有 system:student:add 权限。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体）。
     *
     * @return 无统一返回体（方法返回 void）：Excel 文件流直接写入 HttpServletResponse，
     *         无 data 字段，data 恒为 null；文件名「学生导入模板.xlsx」
     * @apiNote GET /student/import-template（需登录且拥有 system:student:add 权限）
     */
    @SaCheckPermission("system:student:add")
    @GetMapping("/import-template")
    public void downloadTemplate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[下载导入模板], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        // 一行示例数据：用户照着这行的格式填（性别填"男/女"或数字都行——监听器已兼容）
        StuStudentImport sample = new StuStudentImport();
        sample.setStudentNo("20240001");
        sample.setName("张三");
        sample.setGender("男");
        sample.setClassCode("SE2401");
        sample.setEnrollYear("2024");
        sample.setPhone("13800000000");
        sample.setIdCard("370102200601011234");
        sample.setNativePlace("山东济南");
        sample.setDormBuilding("1号楼");
        sample.setDormRoom("302");
        sample.setStatusText("在读");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("学生导入模板.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        EasyExcel.write(response.getOutputStream(), StuStudentImport.class).sheet("学生导入").doWrite(List.of(sample));
    }

    /**
     * 导出花名册（Excel 文件下载）
     *
     * 权限要求：需登录且拥有 system:student:list 权限。导出范围与分页查询相同（数据权限过滤）。
     *
     * @param query 导出筛选条件（所有字段可空）：keyword 姓名/学号/账号模糊匹配；classId 班级 ID；
     *              filterCollegeId 学院筛选、filterClassId 班级筛选（前端筛选推荐用这两个）；
     *              status 学籍状态（0在读 1休学 2退学 3毕业 4入伍保留学籍）；
     *              忽略 pageNum/pageSize，按条件全量导出，数据范围与分页查询一致
     * @return 无统一返回体（方法返回 void）：Excel 文件流直接写入 HttpServletResponse，
     *         无 data 字段，data 恒为 null；文件名「学生花名册.xlsx」
     * @apiNote GET /student/export?classId=1（需登录且拥有 system:student:list 权限）
     */
    @SaCheckPermission("system:student:list")
    @GetMapping("/export")
    public void export(@ModelAttribute StuStudentQuery query, HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出花名册 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // 注意：文件下载直接写响应流，方法返回类型是 void（不是 Result）——浏览器收到的是 xlsx 文件本身
        List<StuStudentExport> rows = stuStudentService.buildExportRows(query);
        // ① 响应头 1：告诉浏览器"这是 Excel 文件"（MIME 类型）
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        // ② 响应头 2：Content-Disposition=attachment 触发"下载"而不是"打开"；
        //    filename*=utf-8'' 是 RFC 5987 规范的中文文件名写法（直接拼中文会乱码）；
        //    URLEncoder 把中文转成 %E5%AD%A6... 形式，再把 + 换回 %20
        String fileName = URLEncoder.encode("学生花名册.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        // ③ EasyExcel 直接把数据写进响应输出流（不落盘生成临时文件，写完浏览器就开始下载）
        EasyExcel.write(response.getOutputStream(), StuStudentExport.class).sheet("花名册").doWrite(rows);
    }
}
