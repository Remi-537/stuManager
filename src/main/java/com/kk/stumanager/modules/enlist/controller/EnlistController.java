package com.kk.stumanager.modules.enlist.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistAttachmentInput;
import com.kk.stumanager.modules.enlist.dto.EnlistEditDTO;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistPoliticalQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRosterImport;
import com.kk.stumanager.modules.enlist.dto.EnlistTuitionImport;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import com.kk.stumanager.modules.enlist.vo.EnlistAttachmentVO;
import com.kk.stumanager.modules.enlist.vo.EnlistCompensationExport;
import com.kk.stumanager.modules.enlist.vo.EnlistFamilyExport;
import com.kk.stumanager.modules.enlist.vo.EnlistGrantExport;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalExport;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRosterExport;
import com.kk.stumanager.modules.enlist.vo.EnlistTuitionExport;
import com.kk.stumanager.modules.student.service.ImportReferenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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

/** 征兵入伍（第 38 课；第 75 课扩展花名册/学费资助/材料附件）。 */
@Slf4j
@Validated
@RestController
@RequestMapping("/enlist")
public class EnlistController {

    private final EnlistService enlistService;
    private final ImportReferenceService importReferenceService;

    public EnlistController(EnlistService enlistService, ImportReferenceService importReferenceService) {
        this.enlistService = enlistService;
        this.importReferenceService = importReferenceService;
    }

    // 权限：需登录且拥有 enlist:apply 权限（学生本人登记）。
    /**
     * 登记应征
     *
     * 学生本人登记；一人一年一条在途记录，驳回后可重新登记（产生新记录）。
     *
     * @param dto 登记入参（JSON 请求体，必填）：applyYear 应征年份（必填，yyyy）、
     *            branch 军种意向 1陆军 2海军 3空军 4火箭军 5武警 6其他（必填）、
     *            contactPhone 联系电话（可空）、remark 备注（可空，≤500 字）
     * @return 统一返回体，data 为新登记 ID（Long）；无学生档案 code=400；
     *         当年已有在途记录 code=400
     */
    @SaCheckPermission("enlist:apply")
    @OperationLog(module = "征兵入伍", action = "登记应征")
    @PostMapping
    public Result<Long> apply(@RequestBody @Valid EnlistApplyCreate dto,
                              HttpServletRequest request) {
        log.info("用户[{}] 请求[登记应征 year={} branch={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getApplyYear(), dto.getBranch(),
                IPUtils.getClientIp(request));
        return Result.success(enlistService.apply(dto));
    }

    // 权限：需登录且拥有 enlist:apply 权限（学生本人）。
    /**
     * 分页查询我的应征
     *
     * 仅返回登录学生本人的登记记录，按登记时间倒序。
     *
     * @param query 查询条件（URL 查询串，全部可空）：applyYear 应征年份、branch 军种意向、
     *              source 入伍来源 1地方入伍 2学校入伍、batch 批次、status 状态、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 EnlistRecordVO（含状态/军种/来源文案）
     */
    @SaCheckPermission("enlist:apply")
    @GetMapping("/my/page")
    public Result<PageResult<EnlistRecordVO>> myPage(@ModelAttribute EnlistRecordQuery query,
                                                     HttpServletRequest request) {
        log.info("用户[{}] 请求[我的应征分页], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(enlistService.myPage(query));
    }

    // 权限：需登录且拥有 enlist:record:list 权限。
    /**
     * 分页查询应征记录
     *
     * 数据范围：院长/书记本院、辅导员本班。
     *
     * @param query 查询条件（URL 查询串，全部可空）：applyYear 应征年份、branch 军种意向、
     *              source 入伍来源、batch 批次、status 状态、
     *              keyword 学生姓名/学号模糊、filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 EnlistRecordVO（含审核人与文案）
     */
    @SaCheckPermission("enlist:record:list")
    @GetMapping("/page")
    public Result<PageResult<EnlistRecordVO>> page(@ModelAttribute EnlistRecordQuery query,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[应征记录分页 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(enlistService.page(query));
    }

    // 权限：学生本人（enlist:apply）或教师查看范围（enlist:record:list）。
    /**
     * 应征详情
     *
     * 学生仅能查看本人记录；教师按数据范围（院长/书记本院、辅导员本班）查看。
     * 返回完整花名册、学费资助字段与材料附件。
     *
     * @param id 记录ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为 EnlistRecordVO（含 attachments：id/name/url/size）
     */
    @SaCheckPermission(value = {"enlist:apply", "enlist:record:list"}, mode = SaMode.OR)
    @GetMapping("/{id}")
    public Result<EnlistRecordVO> detail(@PathVariable @Min(1) Long id,
                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[应征详情 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(enlistService.detail(id));
    }

    // 权限：需拥有 enlist:record:edit 权限（辅导员本班、书记/院长本院）。
    /**
     * 维护征兵信息
     *
     * 教师端编辑花名册、学费资助、银行卡等字段；全量提交，字段传 null 即清空。
     * 记录须在当前教师数据范围内。
     *
     * @param id  记录ID（路径参数，必填，≥1）
     * @param dto 维护入参（JSON 请求体，必填）：source 入伍来源、branch 军种、batch 批次、
     *            nativePlace 籍贯、contactPhone/motherPhone/fatherPhone、homeAddress 家庭地址、
     *            enrollDate/expectedGraduateDate、educationLevel、suspended 是否休学、
     *            enlistPlace 应征地、noticeNo 通知书编号、materialStatus 材料收缴、
     *            schoolingYears 学制、retireTime/resumeTime/graduateTime、
     *            resumeYears/resumeEducationLevel、retireTuitionDue/tuitionAidAmount/tuitionReduceDetail、
     *            tuitionReduceFormSent/grantPaid/grantAmount/tuitionCompensated/compensationAmount、
     *            cardHolder/bankCardNo/bankBranch
     * @return 统一返回体（data 恒为 null）；记录不存在/越权 code=404；参数不合法 code=400
     */
    @SaCheckPermission("enlist:record:edit")
    @OperationLog(module = "征兵入伍", action = "维护征兵信息")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid EnlistEditDTO dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[维护征兵信息 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.update(id, dto);
        return Result.success();
    }

    // 权限：学生本人（enlist:apply）或教师维护（enlist:record:edit）。
    /**
     * 上传材料附件
     *
     * 文件本体先调 POST /file/upload 落盘，再把返回的 name/url/size 提交到本接口；
     * 后端只存元数据，最多 10 个。地址必须是 /file/view/... 或 http(s) 绝对地址。
     *
     * @param id    记录ID（路径参数，必填，≥1）
     * @param input 附件元数据（JSON 请求体，必填）：name 文件名、url 访问地址、size 字节数
     * @return 统一返回体，data 为 EnlistAttachmentVO（id/name/url/size）
     */
    @SaCheckPermission(value = {"enlist:apply", "enlist:record:edit"}, mode = SaMode.OR)
    @OperationLog(module = "征兵入伍", action = "上传材料")
    @PostMapping("/{id}/attachment")
    public Result<EnlistAttachmentVO> addAttachment(@PathVariable @Min(1) Long id,
                                                    @RequestBody EnlistAttachmentInput input,
                                                    HttpServletRequest request) {
        log.info("用户[{}] 请求[征兵材料上传 id={} 文件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, input == null ? null : input.getName(),
                IPUtils.getClientIp(request));
        return Result.success(enlistService.addAttachment(id, input));
    }

    // 权限：学生本人（enlist:apply）或教师维护（enlist:record:edit）。
    /**
     * 删除材料附件
     *
     * @param id           记录ID（路径参数，必填，≥1）
     * @param attachmentId 附件ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；记录/附件不存在或越权 code=404
     */
    @SaCheckPermission(value = {"enlist:apply", "enlist:record:edit"}, mode = SaMode.OR)
    @OperationLog(module = "征兵入伍", action = "删除材料")
    @DeleteMapping("/{id}/attachment/{attachmentId}")
    public Result<Void> deleteAttachment(@PathVariable @Min(1) Long id,
                                         @PathVariable @Min(1) Long attachmentId,
                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[征兵材料删除 id={} attachmentId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, attachmentId, IPUtils.getClientIp(request));
        enlistService.deleteAttachment(id, attachmentId);
        return Result.success();
    }

    // 权限：需拥有 enlist:record:import 权限。
    /**
     * 导入花名册
     *
     * 多 Sheet 自动识别（第 81 课）：花名册（按学号匹配）、政审统计（寄件记录落
     * enlist_political_review）、信息采集表（只覆盖家长/优待金字段）三类 Sheet
     * 各自导入；带标题行/表头不在首行的文件自动定位表头；Excel 串行日期（45536）可解析。
     * 花名册导入后记录状态为「已入伍」。每行独立事务，失败行不影响其他行，错误明细随响应返回。
     *
     * @param file      Excel 文件（multipart/form-data，表单字段名 file，必填）：.xlsx/.xls，≤10MB
     * @param source    入伍来源（query 参数，可空，默认 1）：1地方入伍 2学校入伍
     * @param applyYear 入伍年份（query 参数，必填，yyyy）
     * @return 统一返回体，data 为 EnlistImportResult（total/success/fail/errors，错误含 Sheet 名）
     */
    @SaCheckPermission("enlist:record:import")
    @OperationLog(module = "征兵入伍", action = "导入花名册")
    @PostMapping("/import/roster")
    public Result<EnlistImportResult> importRoster(@RequestParam("file") MultipartFile file,
                                                   @RequestParam(defaultValue = "1") Integer source,
                                                   @RequestParam String applyYear,
                                                   HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[导入征兵花名册 文件={} 大小={}B source={} year={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(),
                source, applyYear, IPUtils.getClientIp(request));
        return Result.success(enlistService.importRoster(file.getInputStream(), source, applyYear));
    }

    // 权限：需拥有 enlist:record:import 权限。
    /**
     * 导入学费资助汇总
     *
     * 多 Sheet 自动识别（第 81 课）：按表头关键词区分退役复学学费减免（原学费资助）、
     * 应征入伍学费补偿、退役学生助学金三种布局，全部按身份证号匹配学生（缺身份证号
     * 按姓名兜底，重名需补身份证号）；各自只更新本布局字段，互不覆盖。
     * 每行独立事务，失败行不影响其他行，错误明细随响应返回。
     *
     * @param file      Excel 文件（multipart/form-data，表单字段名 file，必填）：.xlsx/.xls，≤10MB
     * @param source    入伍来源（query 参数，可空，默认 1）：1地方入伍 2学校入伍
     * @param applyYear 入伍年份（query 参数，必填，yyyy）
     * @return 统一返回体，data 为 EnlistImportResult（total/success/fail/errors，错误含 Sheet 名）
     */
    @SaCheckPermission("enlist:record:import")
    @OperationLog(module = "征兵入伍", action = "导入学费资助")
    @PostMapping("/import/tuition")
    public Result<EnlistImportResult> importTuition(@RequestParam("file") MultipartFile file,
                                                    @RequestParam(defaultValue = "1") Integer source,
                                                    @RequestParam String applyYear,
                                                    HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[导入学费资助汇总 文件={} 大小={}B source={} year={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(),
                source, applyYear, IPUtils.getClientIp(request));
        return Result.success(enlistService.importTuition(file.getInputStream(), source, applyYear));
    }

    // 权限：需拥有 enlist:record:import 权限。
    /**
     * 下载花名册导入模板
     *
     * 生成「征兵花名册导入模板.xlsx」：21 列表头 + 一行示例 + 基础编码参照页。
     *
     * @return 无统一返回体：直接输出 Excel 文件流
     */
    @SaCheckPermission("enlist:record:import")
    @GetMapping("/import/roster/template")
    public void downloadRosterTemplate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[下载征兵花名册模板], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        EnlistRosterImport sample = new EnlistRosterImport();
        sample.setSeq("1");
        sample.setBatch("2026年秋季");
        sample.setCollegeName("信息工程学院");
        sample.setClassName("2024级软件工程1班");
        sample.setStudentNo("20240001");
        sample.setName("张三");
        sample.setGenderText("男");
        sample.setIdCard("37010220060101123X");
        sample.setNativePlace("山东济南");
        sample.setPhone("13800000000");
        sample.setMotherPhone("13900000000");
        sample.setFatherPhone("13700000000");
        sample.setHomeAddress("山东省济南市历下区XX路1号");
        sample.setEnrollDate("2024-09-01");
        sample.setExpectedGraduateDate("2028-06-30");
        sample.setEducationLevel("本科");
        sample.setSuspended("否");
        sample.setEnlistPlace("山东济南");
        sample.setBranchText("陆军");
        sample.setNoticeNo("2026-001");
        sample.setMaterialStatus("已收齐");
        ExcelTemplateUtils.writeSingleSheet(response, "征兵花名册导入模板.xlsx", "花名册",
                EnlistRosterImport.class, List.of(sample), importReferenceService.list());
    }

    // 权限：需拥有 enlist:record:import 权限。
    /**
     * 下载学费资助导入模板
     *
     * 生成「学费资助汇总导入模板.xlsx」：21 列表头 + 一行示例 + 基础编码参照页。
     *
     * @return 无统一返回体：直接输出 Excel 文件流
     */
    @SaCheckPermission("enlist:record:import")
    @GetMapping("/import/tuition/template")
    public void downloadTuitionTemplate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[下载学费资助模板], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        EnlistTuitionImport sample = new EnlistTuitionImport();
        sample.setSeq("1");
        sample.setName("张三");
        sample.setGenderText("男");
        sample.setIdCard("37010220060101123X");
        sample.setSchoolingYears("4");
        sample.setCollegeName("信息工程学院");
        sample.setMajorName("软件工程");
        sample.setClassName("2024级软件工程1班");
        sample.setEnrollDate("2024-09-01");
        sample.setEnlistTime("2026-03-01");
        sample.setRetireTime("2028-03-01");
        sample.setResumeTime("2028-09-01");
        sample.setGraduateTime("2030-06-30");
        sample.setResumeYears("2");
        sample.setResumeEducationLevel("本科");
        sample.setRetireTuitionDue("5000.00");
        sample.setTuitionAidAmount("5000.00");
        sample.setTuitionReduceDetail("学费减免");
        sample.setCardHolder("张三");
        sample.setBankCardNo("6222020000000000000");
        sample.setBankBranch("中国工商银行济南历下支行");
        ExcelTemplateUtils.writeSingleSheet(response, "学费资助汇总导入模板.xlsx", "学费资助汇总",
                EnlistTuitionImport.class, List.of(sample), importReferenceService.list());
    }

    // 权限：需拥有 enlist:record:export 权限。
    /**
     * 导出花名册
     *
     * 导出范围与分页查询一致（院长/书记本院、辅导员本班），按条件全量导出。
     *
     * @param query 导出筛选条件（URL 查询串，全部可空）：applyYear、branch、source、batch、status、
     *              keyword、filterCollegeId、filterClassId；忽略 pageNum/pageSize
     * @return 无统一返回体：直接输出 Excel 文件流，文件名「征兵花名册.xlsx」
     */
    @SaCheckPermission("enlist:record:export")
    @GetMapping("/export/roster")
    public void exportRoster(@ModelAttribute EnlistRecordQuery query,
                             HttpServletRequest request,
                             HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出征兵花名册 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        List<EnlistRosterExport> rows = enlistService.buildRosterExportRows(query);
        writeExcel(response, "征兵花名册.xlsx", "花名册", EnlistRosterExport.class, rows);
    }

    // 权限：需拥有 enlist:record:export 权限。
    /**
     * 导出学费资助汇总（一个文件三个 Sheet，与真实汇总表结构一致）
     *
     * Sheet1 应征入伍学费补偿汇总 / Sheet2 退役复学学费减免汇总 / Sheet3 退役学生助学金汇总，
     * 记录按数据归属自动归类（有补偿金额进补偿表、有资助金额进减免表、有助学金进助学金表，
     * 一条记录可同时出现在多个 Sheet），表头与真实文件逐列一致，导出文件可直接回灌导入。
     *
     * @param query 导出筛选条件（URL 查询串，全部可空）：applyYear、branch、source、batch、status、
     *              keyword、filterCollegeId、filterClassId；忽略 pageNum/pageSize
     * @return 无统一返回体：直接输出 Excel 文件流，文件名「退役复学汇总表.xlsx」
     */
    @SaCheckPermission("enlist:record:export")
    @GetMapping("/export/tuition")
    public void exportTuition(@ModelAttribute EnlistRecordQuery query,
                              HttpServletRequest request,
                              HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出学费资助汇总 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        List<EnlistCompensationExport> compensationRows = enlistService.buildCompensationExportRows(query);
        List<EnlistTuitionExport> reduceRows = enlistService.buildTuitionExportRows(query);
        List<EnlistGrantExport> grantRows = enlistService.buildGrantExportRows(query);

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encoded = URLEncoder.encode("退役复学汇总表.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encoded);
        try (var writer = EasyExcel.write(response.getOutputStream()).build()) {
            var compensationSheet = EasyExcel.writerSheet(0, "应征入伍学费补偿汇总")
                    .head(EnlistCompensationExport.class).build();
            var reduceSheet = EasyExcel.writerSheet(1, "退役复学学费减免汇总")
                    .head(EnlistTuitionExport.class).build();
            var grantSheet = EasyExcel.writerSheet(2, "退役学生助学金汇总")
                    .head(EnlistGrantExport.class).build();
            writer.write(compensationRows, compensationSheet);
            writer.write(reduceRows, reduceSheet);
            writer.write(grantRows, grantSheet);
        }
    }

    // 权限：需拥有 enlist:record:export 权限。
    /**
     * 导出信息采集表（第 81 课）
     *
     * 列结构与「征兵工作资料」信息采集表逐列一致（含父亲信息/母亲信息/家庭优待金双层表头），
     * 家长数据取自 enlist_record 维护字段，导出文件可回灌导入。
     *
     * @param query 导出筛选条件（同 /export/tuition）
     * @return 无统一返回体：直接输出 Excel 文件流，文件名「信息采集表.xlsx」
     */
    @SaCheckPermission("enlist:record:export")
    @GetMapping("/export/family")
    public void exportFamily(@ModelAttribute EnlistRecordQuery query,
                             HttpServletRequest request,
                             HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出信息采集表 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        List<EnlistFamilyExport> rows = enlistService.buildFamilyExportRows(query);
        writeExcel(response, "信息采集表.xlsx", "信息采集表", EnlistFamilyExport.class, rows);
    }

    // 权限：需拥有 enlist:record:list 权限。
    /**
     * 政审统计分页（第 81 课）
     *
     * admin 全量、书记/院长本院、辅导员本班（按导入行的班级/学院文本匹配）。
     *
     * @param query 查询条件：applyYear、keyword、pageNum、pageSize（范围字段服务端重写，传入无效）
     * @return 统一返回体：政审统计分页
     */
    @SaCheckPermission(value = {"enlist:record:list"}, mode = SaMode.OR)
    @GetMapping("/political/page")
    public Result<PageResult<EnlistPoliticalVO>> pagePolitical(@ModelAttribute EnlistPoliticalQuery query,
                                                               HttpServletRequest request) {
        log.info("用户[{}] 请求[政审统计分页 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        return Result.success(enlistService.pagePolitical(query));
    }

    // 权限：需拥有 enlist:record:export 权限。
    /**
     * 导出政审统计（第 81 课）
     *
     * 列结构与「征兵工作资料」政审统计 Sheet 逐列一致，导出文件可回灌导入。
     *
     * @param query 查询条件：applyYear、keyword（忽略分页参数；范围字段服务端重写）
     * @return 无统一返回体：直接输出 Excel 文件流，文件名「政审统计.xlsx」
     */
    @SaCheckPermission("enlist:record:export")
    @GetMapping("/political/export")
    public void exportPolitical(@ModelAttribute EnlistPoliticalQuery query,
                                HttpServletRequest request,
                                HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出政审统计 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        List<EnlistPoliticalExport> rows = enlistService.buildPoliticalExportRows(query);
        writeExcel(response, "政审统计.xlsx", "政审统计", EnlistPoliticalExport.class, rows);
    }

    // 权限：需登录且拥有 enlist:record:confirm 权限（辅导员本班）。
    /**
     * 初审应征登记
     *
     * 已登记 → 初审通过；仅辅导员可操作，且记录须在本班范围内。
     *
     * @param id 登记ID（路径参数，必填，≥1；须为「已登记」状态）
     * @param opinion 初审意见（查询参数，可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:confirm")
    @OperationLog(module = "征兵入伍", action = "初审应征")
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable @Min(1) Long id,
                                @RequestParam(required = false) @Size(max = 500, message = "审批意见最长 500 个字符") String opinion,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[初审应征 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.confirm(id, opinion);
        return Result.success();
    }

    // 权限：需登录且拥有 enlist:record:audit 权限（书记/院长本院）。
    /**
     * 终审应征登记
     *
     * 初审通过 → 终审通过，站内通知学生；仅书记/院长可操作，记录须在本院范围内。
     *
     * @param id 登记ID（路径参数，必填，≥1；须为「初审通过」状态）
     * @param opinion 终审意见（查询参数，可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:audit")
    @OperationLog(module = "征兵入伍", action = "终审应征")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable @Min(1) Long id,
                              @RequestParam(required = false) @Size(max = 500, message = "审批意见最长 500 个字符") String opinion,
                              HttpServletRequest request) {
        log.info("用户[{}] 请求[终审应征 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.audit(id, opinion);
        return Result.success();
    }

    // 权限：需登录且拥有 enlist:record:audit 权限（辅导员/书记两级均可驳回本级记录）。
    /**
     * 驳回应征登记
     *
     * 已登记/初审通过 → 已驳回（终态）；必须写明原因并站内通知学生。
     *
     * @param id  登记ID（路径参数，必填，≥1；须为「已登记」或「初审通过」状态）
     * @param dto 驳回入参（JSON 请求体，必填）：rejectReason 驳回原因（必填，≤500 字）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:audit")
    @OperationLog(module = "征兵入伍", action = "驳回应征")
    @PutMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid EnlistRejectCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[驳回应征 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.reject(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 enlist:record:complete 权限（书记/院长）。
    /**
     * 标记已入伍
     *
     * 终审通过 → 已入伍，站内通知学生。
     *
     * @param id 登记ID（路径参数，必填，≥1；须为「终审通过」状态）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:complete")
    @OperationLog(module = "征兵入伍", action = "标记入伍")
    @PutMapping("/{id}/complete")
    public Result<Void> complete(@PathVariable @Min(1) Long id,
                                 HttpServletRequest request) {
        log.info("用户[{}] 请求[标记入伍 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.complete(id);
        return Result.success();
    }

    /** Excel 下载响应：统一中文文件名与 MIME（与花名册/学生导出同口径）。 */
    private static void writeExcel(HttpServletResponse response, String fileName, String sheetName,
                                   Class<?> head, List<?> rows) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encoded);
        EasyExcel.write(response.getOutputStream(), head).sheet(sheetName).doWrite(rows);
    }
}
