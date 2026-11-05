package com.kk.stumanager.modules.student.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.student.dto.StuStudentArchiveBatch;
import com.kk.stumanager.modules.student.dto.StuStudentArchiveCreate;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;
import com.kk.stumanager.modules.student.dto.StuStudentImportTemplate;
import com.kk.stumanager.modules.student.dto.StuStudentQuery;
import com.kk.stumanager.modules.student.service.ImportReferenceService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.StuArchiveLogVO;
import com.kk.stumanager.modules.student.vo.StuStudentExport;
import com.kk.stumanager.modules.student.vo.StuStudentVO;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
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
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.student.entity.StuStudent;

/** 学生档案 */
@Slf4j
@RestController
@RequestMapping("/student")
public class StuStudentController {

    private final StuStudentService stuStudentService;
    private final ImportReferenceService importReferenceService;
    private final ObjectMapper objectMapper;

    public StuStudentController(StuStudentService stuStudentService,
                                ImportReferenceService importReferenceService,
                                ObjectMapper objectMapper) {
        this.stuStudentService = stuStudentService;
        this.importReferenceService = importReferenceService;
        this.objectMapper = objectMapper;
    }

    // 权限：需登录且拥有 system:student:list 权限。 数据范围：dean/书记本院 / 辅导员本班 / 学生本人（Service 层自动过滤）。
    /**
     * 分页查询学生
     *
     * @param query 分页查询条件（所有字段可空）：keyword 姓名/学号/账号模糊匹配；classId 班级 ID；
     *              filterCollegeId 学院筛选、filterClassId 班级筛选（前端筛选推荐用这两个，不会被数据权限覆盖）；
     *              status 学籍状态（0在读 1休学 2退学 3毕业 4入伍保留学籍）；pageNum 页码（默认 1）；
     *              pageSize 每页条数（默认 10）；deleted 删除状态（0正常 1已删除；当前接口仅返回未删除数据）；
     *              collegeId/userId/classIds/offset 为内部字段，前端无需传（Service 自动填充）
     * @return 统一返回体，data 为分页结果（total 总条数 + records `StuStudentVO` 列表，
     *         含账号与班级链信息，身份证号已脱敏）
     */
    @SaCheckPermission("system:student:list")
    @GetMapping("/page")
    public Result<PageResult<StuStudentVO>> page(@ModelAttribute StuStudentQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询学生 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.page(query));
    }

    // 权限：需登录且拥有 system:student:list 权限。越权访问（学生查别人）时 code=403。
    /**
     * 按 ID 查询学生详情
     *
     * @param id 学生档案 ID（路径参数，必须为正整数）
     * @return 统一返回体，data 为 `StuStudentVO`（含账号与班级链信息，身份证已脱敏）；不存在时 code=404
     */
    @SaCheckPermission("system:student:list")
    @GetMapping("/{id}")
    public Result<StuStudentVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询学生详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.findById(id));
    }

    // 权限：需登录且拥有 system:student:add 权限。
    /**
     * 学生建档
     *
     * 同时自动创建登录账号、学生角色与档案（跨模块事务双写）。
     *
     * @param dto 建档入参（JSON，字段详见 `StuStudentCreate`）：studentNo 学号（必填，3~50 位，
     *            同时作为登录账号 username）；password 初始密码（可空，留空则使用统一初始密码 123456）；
     *            name 姓名（必填，≤50 字）；gender 性别（0未知 1男 2女，默认 0）；classId 班级 ID（可空，空=未分班）；
     *            classCode 班级编码（可空，与 classId 二选一，classId 优先）；status 学籍状态（0~4，默认 0）；
     *            其余 birthDate/idCard/phone 等字段均可空
     * @return 统一返回体，data 为 `InitialCredentialVO`（id/account/realName/initialPassword）；
     *         学号重复/班级不存在时 code=400；本人首次登录会被强制改密
     */
    @SaCheckPermission("system:student:add")
    @OperationLog(module = "学生档案", action = "建档")
    @PostMapping
    public Result<InitialCredentialVO> create(@RequestBody @Valid StuStudentCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[建档 学号={}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getStudentNo(), IPUtils.getClientIp(request));
        return Result.success(stuStudentService.createWithCredential(dto));
    }

    // 权限：需登录且拥有 system:student:update 权限。学号/账号不可修改，班级可改（转班）。越权时 code=403。
    /**
     * 编辑学生档案
     *
     * @param id  学生档案 ID（路径参数，必须为正整数）
     * @param dto 编辑入参（JSON，字段同建档 `StuStudentCreate`）：studentNo 学号仅作占位、不生效；
     *            classId 可改（转班）；status/gender/phone 等其余字段按需覆盖
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:student:update")
    @OperationLog(module = "学生档案", action = "编辑学生")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid StuStudentCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 system:student:delete 权限。越权时 code=403。
    /**
     * 逻辑删除学生
     *
     * 逻辑删除：仅标记删除状态，记录仍保留。
     *
     * @param id 学生档案 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:student:delete")
    @OperationLog(module = "学生档案", action = "删除学生")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 system:student:delete 权限。操作不可恢复，前端需弹窗二次确认。越权时 code=403。 说明：只删除档案；登录账号（sys_user）生命周期独立，需在用户管理里另行删除。
    /**
     * 彻底删除学生
     *
     * 物理删除，记录从库中移除。
     *
     * @param id 学生档案 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:student:delete")
    @OperationLog(module = "学生档案", action = "彻底删除学生")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.deleteHard(id);
        return Result.success();
    }

    // ===== Excel 导入导出 =====

    // 权限：需登录且拥有 system:student:add 权限。逐行容错：坏行不影响好行，返回逐行错误明细。
    /**
     * 批量导入学生
     *
     * 上传 Excel（.xlsx/.xls）批量建档。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB；表头与列含义见「下载导入模板」接口
     * @return 统一返回体，data 为 `StuStudentImportResult`（total 总行数 / success 成功行数 /
     *         fail 失败行数 / errors 逐行错误明细：rowNum、studentNo、reason；
     *         initialCredentials 为成功建档的初始密码：studentNo、name、initialPassword（统一 123456，首次登录强制改密））
     */
    @SaCheckPermission("system:student:add")
    @OperationLog(module = "学生档案", action = "批量导入")
    @PostMapping("/import")
    public Result<StuStudentImportResult> importExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "classMappings", required = false) String classMappings,
            HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[批量导入学生 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        Map<String, Long> mappings = Map.of();
        if (classMappings != null && !classMappings.isBlank()) {
            mappings = objectMapper.readValue(classMappings, new TypeReference<Map<String, Long>>() {
            });
        }
        // 只把「字节流」交给 Service（分层边界：Service 不认识 MultipartFile，只认 InputStream）
        return Result.success(stuStudentService.importExcel(file.getInputStream(), mappings));
    }

    // 权限：需登录且拥有 system:student:add 权限。
    /**
     * 导入预检
     *
     * 只解析并校验不落库；返回缺失班级列表（missingClasses），前端据此弹窗确认
     * “使用已有班级”或“新建班级”，确认后再正式导入。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file）
     * @return 统一返回体，data 为预检结果（total/success/fail/errors/missingClasses）
     */
    @SaCheckPermission("system:student:add")
    @PostMapping("/import/precheck")
    public Result<StuStudentImportResult> precheckImport(@RequestParam("file") MultipartFile file,
                                                         HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[导入预检 文件={} 大小={}B], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), IPUtils.getClientIp(request));
        return Result.success(stuStudentService.precheckImport(file.getInputStream()));
    }

    // 权限：需登录且拥有 system:student:add 权限。 报告内容：有错误时每行 = 行号/学号/失败原因；全部通过时单行"全部校验通过（共 N 行）"。 用法：先校验拿报告 → 照报告改 Excel → 再正式 POST /import。
    /**
     * 导入前校验
     *
     * dry-run：不建档，只校验并返回「导入校验报告.xlsx」下载。
     *
     * @param file Excel 文件（multipart/form-data，表单字段名 file，必填）：仅支持 .xlsx/.xls，
     *             单文件 ≤10MB；只校验不建档，校验规则与正式导入完全一致
     * @return 无统一返回体：直接输出 Excel 文件流，data 恒为 null；文件名「导入校验报告.xlsx」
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

    // 权限：需登录且拥有 system:student:add 权限。
    /**
     * 下载导入模板
     *
     * 生成「学生导入模板.xlsx」：表头 + 一行示例数据，用户照着填。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体）。
     *
     * @return 无统一返回体：直接输出 Excel 文件流，data 恒为 null；文件名「学生导入模板.xlsx」
     */
    @SaCheckPermission("system:student:add")
    @GetMapping("/import-template")
    public void downloadTemplate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[下载导入模板], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        // 一行示例数据：严格按 38 列录取表格生成
        StuStudentImportTemplate sample = new StuStudentImportTemplate();
        sample.setAdmissionNoticeNo("20260001");
        sample.setCandidateNo("2632010001");
        sample.setName("张三");
        sample.setClassName("23软件工程技术(本科)1班");
        sample.setStudentNo("20260001");
        sample.setGender("男");
        sample.setForeignLanguage("英语");
        sample.setSourceProvince("江苏省");
        sample.setSpecialty("篮球");
        sample.setVolunteerNo("1");
        sample.setAdmissionScore("459");
        sample.setCollegeName("信息学院");
        sample.setMajorName("软件工程技术(本科)");
        sample.setBirthDate("2004-09-30");
        sample.setPoliticalStatus("群众");
        sample.setNationality("汉族");
        sample.setCandidateType("秋季统考");
        sample.setExamCategory("普通类（物理等科目类）");
        sample.setCandidateCategory("城市应届");
        sample.setGraduationCategory("普通高中毕业");
        sample.setHighSchoolCode("32128306");
        sample.setHighSchool("XX中学");
        sample.setNationality1("汉族");
        sample.setHouseholdRegistration("江苏省XX市");
        sample.setIdType("居民身份证");
        sample.setContactAddress("江苏省XX市XX路XX号");
        sample.setPostalCode("210000");
        sample.setPhone1("13800000000");
        sample.setPhone2("13900000000");
        sample.setRecipient("张三");
        sample.setRewardsPunishments("无");
        sample.setTotalScore("505");
        sample.setInformationTechnologyScore("90");
        sample.setBonusScore("0");
        sample.setCultureTotalScore("505");
        sample.setCultureAdmissionScore("505");
        sample.setMajorBaseScore("225");
        ExcelTemplateUtils.writeSingleSheet(response, "学生导入模板.xlsx", "学生导入",
                StuStudentImportTemplate.class, List.of(sample), importReferenceService.list());
    }

    // 权限：需登录且拥有 system:student:list 权限。导出范围与分页查询相同（数据权限过滤）。
    /**
     * 导出花名册
     *
     * 直接下载 Excel 文件「学生花名册.xlsx」。
     *
     * @param query 导出筛选条件（所有字段可空）：keyword 姓名/学号/账号模糊匹配；classId 班级 ID；
     *              filterCollegeId 学院筛选、filterClassId 班级筛选（前端筛选推荐用这两个）；
     *              status 学籍状态（0在读 1休学 2退学 3毕业 4入伍保留学籍）；
     *              忽略 pageNum/pageSize，按条件全量导出，数据范围与分页查询一致
     * @return 无统一返回体：直接输出 Excel 文件流，data 恒为 null；文件名「学生花名册.xlsx」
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

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 学生档案回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<StuStudent>> recycleStuStudentPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[学生档案回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(stuStudentService.recycleStuStudentPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 学生档案回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "学生档案", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreStuStudent(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[学生档案回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.restoreStuStudent(id);
        return Result.success();
    }

    // ===== 学生数据归档 =====

    // 权限：需拥有 system:student:archive:list（默认仅 admin 授权）。
    /**
     * 分页查询归档学生
     *
     * 只返回已归档（archived=1）的学生；常规列表不展示这些记录。
     *
     * @param query 分页查询条件：keyword 姓名/学号/账号模糊匹配；status 学籍状态；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10，上限 100）
     * @return 统一返回体，data 为归档学生分页结果（含归档时间、归档原因、操作人）
     */
    @SaCheckPermission("system:student:archive:list")
    @GetMapping("/archive/page")
    public Result<PageResult<StuStudentVO>> archivePage(@ModelAttribute StuStudentQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[归档学生分页 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.archivePage(query));
    }

    // 权限：需拥有 system:student:archive:manage（默认仅 admin 授权）。
    /**
     * 查询整班待归档名单
     *
     * 返回指定班级下“毕业 + 未归档 + 未删除”的学生，供操作人员在批量归档前核对。
     *
     * @param classId 班级 ID（路径参数，必填）
     * @return 统一返回体，data 为待归档学生列表
     */
    @SaCheckPermission("system:student:archive:manage")
    @GetMapping("/archive/class/{classId}/candidates")
    public Result<List<StuStudentVO>> archiveCandidates(@PathVariable Long classId, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询整班待归档名单 classId={}], IP地址为 {}", StpUtil.getLoginIdAsString(), classId, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.archiveCandidates(classId));
    }

    // 权限：需拥有 system:student:archive:manage（默认仅 admin 授权）。前端需二次确认。
    /**
     * 归档单个学生
     *
     * 仅休学/退学/毕业学生可归档；归档后数据保留可编辑，但不可物理删除。
     *
     * @param id  学生档案 ID（路径参数，必填）
     * @param dto 归档入参：reason 归档原因（必填，≤500 字）
     * @return 统一返回体，data 恒为 null
     */
    @SaCheckPermission("system:student:archive:manage")
    @OperationLog(module = "学生档案", action = "归档学生")
    @PostMapping("/{id}/archive")
    public Result<Void> archive(@PathVariable Long id,
                                @RequestBody @Valid StuStudentArchiveCreate dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[归档学生 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        stuStudentService.archive(id, dto.getReason());
        return Result.success();
    }

    // 权限：需拥有 system:student:archive:manage（默认仅 admin 授权）。批量需展示名单并二次确认。
    /**
     * 整班批量归档
     *
     * 只允许毕业学生；studentIds 必须是当前待归档名单的子集，名单变化则整批失败。
     *
     * @param dto 批量归档入参：classId 班级 ID（必填）；studentIds 待归档档案 ID（必填，≤500）；
     *            reason 归档原因（必填，≤500 字）
     * @return 统一返回体，data 为实际归档人数
     */
    @SaCheckPermission("system:student:archive:manage")
    @OperationLog(module = "学生档案", action = "整班归档")
    @PostMapping("/archive/batch")
    public Result<Integer> batchArchive(@RequestBody @Valid StuStudentArchiveBatch dto,
                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[整班归档 classId={} count={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getClassId(), dto.getStudentIds().size(), IPUtils.getClientIp(request));
        return Result.success(stuStudentService.batchArchive(dto));
    }

    // 权限：需拥有 system:student:archive:list（默认仅 admin 授权）。
    /**
     * 查询学生的归档历史
     *
     * @param id 学生档案 ID（路径参数，必填）
     * @return 统一返回体，data 为归档日志列表（操作人、操作时间、归档原因、批次号）
     */
    @SaCheckPermission("system:student:archive:list")
    @GetMapping("/{id}/archive/logs")
    public Result<List<StuArchiveLogVO>> archiveLogs(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[学生归档历史 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(stuStudentService.archiveLogs(id));
    }

}