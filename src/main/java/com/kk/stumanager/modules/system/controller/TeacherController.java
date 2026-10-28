package com.kk.stumanager.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.student.service.ImportReferenceService;
import com.kk.stumanager.modules.system.dto.TeacherCreate;
import com.kk.stumanager.modules.system.dto.TeacherImport;
import com.kk.stumanager.modules.system.dto.TeacherImportResult;
import com.kk.stumanager.modules.system.dto.TeacherQuery;
import com.kk.stumanager.modules.system.dto.TeacherUpdate;
import com.kk.stumanager.modules.system.service.SysTeacherService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import com.kk.stumanager.modules.system.vo.TeacherExport;
import com.kk.stumanager.modules.system.vo.TeacherVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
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

/** 教师管理 */
// 第 51 课：教师人事资料窗口。学生看不到本模块；教师本人只能看到并维护自己那一条。
@Slf4j
@Validated
@RestController
@RequestMapping("/system/teacher")
public class TeacherController {

    private final SysTeacherService sysTeacherService;
    private final ImportReferenceService importReferenceService;

    public TeacherController(SysTeacherService sysTeacherService,
                             ImportReferenceService importReferenceService) {
        this.sysTeacherService = sysTeacherService;
        this.importReferenceService = importReferenceService;
    }

    // 权限：需登录且拥有 system:teacher:list 权限。数据范围：admin 全部 / 院长与书记本院 / 其他教师仅本人。
    /**
     * 分页查询教师
     *
     * @param query 查询条件（全部以 query string 传入，均可空）：keyword 账号/姓名/工号模糊关键字、
     *              roleCode 角色（dean/secretary/counselor）、filterCollegeId 学院筛选、
     *              status 状态（0正常/1停用）、pageNum 页码、pageSize 每页条数（上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为分页结果（total 总条数、records 为 `TeacherVO` 列表，
     *         不含密码、手机号已脱敏，并带角色中文名与学院名）
     */
    @SaCheckPermission("system:teacher:list")
    @GetMapping("/page")
    public Result<PageResult<TeacherVO>> page(@ModelAttribute TeacherQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询教师 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        return Result.success(sysTeacherService.page(query));
    }

    // 权限：需登录且拥有 system:teacher:list 权限。超出数据范围时 code=403。
    /**
     * 查询教师详情
     *
     * @param id 教师账号 ID（路径参数，必填正整数）
     * @return 统一返回体；成功时 code=200 且 data 为 `TeacherVO`（手机号已脱敏）；不存在时 code=404，不在数据范围内时 code=403
     */
    @SaCheckPermission("system:teacher:list")
    @GetMapping("/{id}")
    public Result<TeacherVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询教师详情 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(sysTeacherService.findById(id));
    }

    // 权限：需登录且拥有 system:teacher:add 权限。工号即登录账号，初始密码统一 123456（首次登录强制改密）。
    /**
     * 新增教师
     *
     * @param dto 新增入参 `TeacherCreate`（JSON 请求体，必填）：userNo 工号（必填，2~50 位，同时作为登录账号）、
     *            realName 姓名（必填，最长 50 字符）、roleCode 角色（必填，dean/secretary/counselor）、
     *            collegeId 归属学院（院长/书记必填）、phone 联系电话、email 邮箱、status 状态（0正常/1停用，默认 0）
     * @return 统一返回体；成功时 code=200 且 data 为 `InitialCredentialVO`（id/account/realName/initialPassword）；
     *         工号已存在或角色/学院非法时 code=400；本人首次登录会被强制改密
     */
    @SaCheckPermission("system:teacher:add")
    @OperationLog(module = "教师管理", action = "新增教师")
    @PostMapping
    public Result<InitialCredentialVO> create(@RequestBody @Valid TeacherCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增教师 工号={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getUserNo(), IPUtils.getClientIp(request));
        return Result.success(sysTeacherService.createWithCredential(dto));
    }

    // 权限：需登录且拥有 system:teacher:update 权限。管理岗可改全部字段；教师本人改自己时只放行手机号与邮箱。
    /**
     * 编辑教师
     *
     * @param id  教师账号 ID（路径参数，必填正整数）
     * @param dto 编辑入参 `TeacherUpdate`（JSON 请求体，字段均可空，只覆盖提交项）：realName 姓名、
     *            roleCode 角色、collegeId 归属学院、phone 联系电话、email 邮箱、status 状态（0正常/1停用）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；不存在时 code=404，越权时 code=403，参数非法时 code=400
     */
    @SaCheckPermission("system:teacher:update")
    @OperationLog(module = "教师管理", action = "编辑教师")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid TeacherUpdate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑教师 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysTeacherService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 system:teacher:delete 权限。逻辑删除，可在回收站恢复；越权时 code=403。
    /**
     * 删除教师
     *
     * @param id 教师账号 ID（路径参数，必填正整数）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null（逻辑删除，登录账号保留在回收站可恢复）；
     *         不存在时 code=404，非管理岗或删自己时 code=403 或 code=400
     */
    @SaCheckPermission("system:teacher:delete")
    @OperationLog(module = "教师管理", action = "删除教师")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除教师 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysTeacherService.delete(id);
        return Result.success();
    }

    // ===== Excel 导入导出 =====

    // 权限：需登录且拥有 system:teacher:import 权限。逐行容错：坏行不影响好行，返回逐行错误明细。
    /**
     * 批量导入教师
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB；表头与列含义见「下载教师导入模板」接口
     * @return 统一返回体，data 为 `TeacherImportResult`（total 总行数 / success 成功行数 /
     *         fail 失败行数 / errors 逐行错误明细：rowNum、userNo、reason；
     *         initialCredentials 为成功建号的初始密码：userNo、realName、initialPassword（统一 123456，首次登录强制改密））
     */
    @SaCheckPermission("system:teacher:import")
    @OperationLog(module = "教师管理", action = "批量导入教师")
    @PostMapping("/import")
    public Result<TeacherImportResult> importExcel(@RequestParam("file") MultipartFile file,
                                                   HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[批量导入教师 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        // 只把「字节流」交给 Service（分层边界：Service 不认识 MultipartFile，只认 InputStream）
        return Result.success(sysTeacherService.importExcel(file.getInputStream()));
    }

    // 权限：需登录且拥有 system:teacher:import 权限。用法：先校验拿报告 → 照报告改 Excel → 再正式导入。
    /**
     * 导入前校验
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：只校验不落库，规则与正式导入完全一致
     * @return 无统一返回体：直接输出 Excel 文件流「教师导入校验报告.xlsx」，每行为 行号/工号/失败原因，全部通过时单行提示
     */
    @SaCheckPermission("system:teacher:import")
    @PostMapping("/import/check")
    public void checkImport(@RequestParam("file") MultipartFile file, HttpServletRequest request,
                            HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导入前校验教师 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        TeacherImportResult result = sysTeacherService.checkImport(file.getInputStream());
        List<TeacherImportResult.ImportError> errors = result.getErrors();
        if (errors.isEmpty()) {
            // 全部通过：报告里放一行提示（借用 ImportError 的三列表达）
            TeacherImportResult.ImportError ok = new TeacherImportResult.ImportError();
            ok.setRowNum(0);
            ok.setUserNo("-");
            ok.setReason("全部校验通过（共 " + result.getTotal() + " 行）");
            errors = List.of(ok);
        }
        writeExcelHeader(response, "教师导入校验报告.xlsx");
        EasyExcel.write(response.getOutputStream(), TeacherImportResult.ImportError.class)
                .sheet("校验报告").doWrite(errors);
    }

    // 权限：需登录且拥有 system:teacher:import 权限。
    /**
     * 下载教师导入模板
     *
     * @return 无统一返回体：直接输出 Excel 文件流，文件名为「教师导入模板.xlsx」，含表头与两行示例数据
     */
    @SaCheckPermission("system:teacher:import")
    @GetMapping("/import-template")
    public void downloadTemplate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[下载教师导入模板], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        TeacherImport sample = new TeacherImport();
        sample.setUserNo("T1001");
        sample.setRealName("李老师");
        sample.setRoleText("辅导员");
        sample.setCollegeCode("GSIT");
        sample.setClassCode("02532401");
        sample.setPhone("13800000000");
        sample.setEmail("teacher@example.edu.cn");
        sample.setStatusText("正常");
        ExcelTemplateUtils.writeSingleSheet(response, "教师导入模板.xlsx", "教师导入",
                TeacherImport.class, List.of(sample), importReferenceService.list());
    }

    // 权限：需登录且拥有 system:teacher:export 权限。导出范围与分页查询一致（数据权限过滤），手机号为明文。
    /**
     * 导出教师花名册
     *
     * @param query 导出筛选条件（均可空，与分页查询同一套）：keyword、roleCode、filterCollegeId、status；
     *              pageNum/pageSize 被忽略（按条件全量导出）
     * @return 无统一返回体：直接输出 Excel 文件流，文件名为「教师花名册.xlsx」
     */
    @SaCheckPermission("system:teacher:export")
    @OperationLog(module = "教师管理", action = "导出教师花名册")
    @GetMapping("/export")
    public void export(@ModelAttribute TeacherQuery query, HttpServletRequest request,
                       HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出教师花名册 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        List<TeacherExport> rows = sysTeacherService.buildExportRows(query);
        writeExcelHeader(response, "教师花名册.xlsx");
        EasyExcel.write(response.getOutputStream(), TeacherExport.class).sheet("教师花名册").doWrite(rows);
    }

    /** Excel 响应头三件套（与项目其他导出同一套 RFC 5987 中文文件名写法，直接拼中文会乱码） */
    private static void writeExcelHeader(HttpServletResponse response, String fileName) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encoded);
    }
}