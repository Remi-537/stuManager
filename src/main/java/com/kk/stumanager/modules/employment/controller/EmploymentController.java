package com.kk.stumanager.modules.employment.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentImportResult;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.dto.EmploymentUpdateCreate;
import com.kk.stumanager.modules.employment.entity.EmployerNature;
import com.kk.stumanager.modules.employment.entity.EmploymentAgreementType;
import com.kk.stumanager.modules.employment.service.EmploymentService;
import com.kk.stumanager.modules.employment.vo.EmploymentClassOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentDetailExport;
import com.kk.stumanager.modules.employment.vo.EmploymentOverviewExport;
import com.kk.stumanager.modules.employment.vo.EmploymentOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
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
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 就业升学（立项；改为纸质协议台账 + 导入导出）。 */
@Slf4j
@Validated
@RestController
@RequestMapping("/employment")
public class EmploymentController {

    private final EmploymentService employmentService;

    public EmploymentController(EmploymentService employmentService) {
        this.employmentService = employmentService;
    }

    // 权限：需登录且拥有 employment:fill 权限（学生本人填报）。
    /**
     * 填报就业升学信息
     *
     * 学生本人填报；一人一年可多条协议（换单位/毁约重签后旧协议作废）。
     *
     * @param dto 填报入参（JSON 请求体）：graduateYear、agreementType、单位/院校信息、
     *            employerNature、applyDate、stampDate、teacherName、remark
     * @return 统一返回体，data 为新记录 ID；无档案/未分班/已就业缺日期 code=400
     */
    @SaCheckPermission("employment:fill")
    @OperationLog(module = "就业升学", action = "填报")
    @PostMapping("/fill")
    public Result<Long> fill(@RequestBody @Valid EmploymentFillCreate dto,
                             HttpServletRequest request) {
        log.info("用户[{}] 请求[填报就业 year={} type={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getGraduateYear(), dto.getAgreementType(),
                IPUtils.getClientIp(request));
        return Result.success(employmentService.fill(dto));
    }

    // 权限：需登录且拥有 employment:fill 权限（学生本人查看）。
    /**
     * 分页查询我的就业协议
     *
     * @param query 查询条件（URL 查询串）：graduateYear、agreementType、stage、status、pageNum、pageSize
     * @return 统一返回体，data 为 {total, records}
     */
    @SaCheckPermission("employment:fill")
    @GetMapping("/my/page")
    public Result<PageResult<EmploymentRecordVO>> myPage(@ModelAttribute EmploymentRecordQuery query,
                                                          HttpServletRequest request) {
        log.info("用户[{}] 请求[我的就业协议分页], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(employmentService.myPage(query));
    }

    // 权限：需登录且拥有 employment:list 权限（辅导员本班、书记/院长本院）。
    /**
     * 分页查询就业协议
     *
     * 数据范围：院长/书记本院、辅导员本班。
     *
     * @param query 查询条件（URL 查询串）：graduateYear、agreementType、stage、employerNature、
     *              invalid、status、keyword、filterCollegeId、filterClassId、pageNum、pageSize
     * @return 统一返回体，data 为 {total, records}
     */
    @SaCheckPermission("employment:list")
    @GetMapping("/page")
    public Result<PageResult<EmploymentRecordVO>> page(@ModelAttribute EmploymentRecordQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[就业协议分页], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(employmentService.page(query));
    }

    // 权限：需登录且拥有 employment:list 权限（班级总览）。
    /**
     * 班级总览
     *
     * 班级人数 / 申请纸质协议数 / 网签完成数 / 个体工商户数量 / 网签完成百分比，
     * 数据按学生取最新一条未作废且已确认记录。
     *
     * @param query 查询条件（URL 查询串）：graduateYear、filterCollegeId、filterClassId
     * @return 统一返回体，data 为 {graduateYear, records, total}
     */
    @SaCheckPermission("employment:list")
    @GetMapping("/class-overview")
    public Result<EmploymentOverviewVO> classOverview(@ModelAttribute EmploymentRecordQuery query,
                                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[就业班级总览 year={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                query.getGraduateYear(), IPUtils.getClientIp(request));
        return Result.success(employmentService.overview(query));
    }

    // 权限：需登录且拥有 employment:confirm 权限（辅导员本班确认/驳回）。
    /**
     * 确认/驳回就业填报
     *
     * 辅导员本班操作；确认通过无须原因，驳回须写明原因。
     *
     * @param id  记录ID（路径参数，必填，≥1；须为「待确认」状态）
     * @param dto 确认入参（JSON 请求体）：approved 是否通过、rejectReason 驳回原因
     * @return 统一返回体（data 恒为 null）；不存在 code=404；越权 code=403；状态不允许 code=400
     */
    @SaCheckPermission("employment:confirm")
    @OperationLog(module = "就业升学", action = "确认填报")
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable @Min(1) Long id,
                                @RequestBody @Valid EmploymentConfirmCreate dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[确认就业 id={} approved={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getApproved(), IPUtils.getClientIp(request));
        employmentService.confirm(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 employment:list 权限（辅导员/书记/院长查看统计）。
    /**
     * 去向统计
     *
     * 每生取最新一条未作废且已确认记录，按 5 类去向汇总，含占比。
     *
     * @param graduateYear 毕业年份（URL 查询参数，可空=全部）
     * @return 统一返回体，data 为 5 条 EmploymentStatsVO（无数据的类型 count=0）
     */
    @SaCheckPermission("employment:list")
    @GetMapping("/stats")
    public Result<List<EmploymentStatsVO>> stats(@RequestParam(required = false) String graduateYear,
                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[就业统计 year={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                graduateYear, IPUtils.getClientIp(request));
        return Result.success(employmentService.stats(graduateYear));
    }

    // 权限：需登录且拥有 employment:edit 权限（辅导员/admin 维护）。
    /**
     * 编辑就业协议
     *
     * 导入后的信息维护入口；阶段按日期推导，也允许显式指定。
     *
     * @param id  记录ID（路径参数，必填，≥1；已作废记录不可编辑）
     * @param dto 编辑入参（JSON 请求体）
     * @return 统一返回体（data 恒为 null）
     */
    @SaCheckPermission("employment:edit")
    @OperationLog(module = "就业升学", action = "编辑协议")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid EmploymentUpdateCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑就业协议 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                id, IPUtils.getClientIp(request));
        employmentService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 employment:edit 权限（辅导员/admin 维护）。
    /**
     * 作废/恢复就业协议
     *
     * 换单位、毁约重签后把旧协议作废，统计自动取该生最新有效记录。
     *
     * @param id      记录ID（路径参数）
     * @param invalid 1=作废（默认） 0=恢复
     * @return 统一返回体（data 恒为 null）
     */
    @SaCheckPermission("employment:edit")
    @OperationLog(module = "就业升学", action = "协议作废")
    @PutMapping("/{id}/invalid")
    public Result<Void> setInvalid(@PathVariable @Min(1) Long id,
                                   @RequestParam(defaultValue = "1") Integer invalid,
                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[作废就业协议 id={} invalid={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                id, invalid, IPUtils.getClientIp(request));
        employmentService.setInvalid(id, invalid);
        return Result.success();
    }

    // 权限：需登录且拥有 employment:import 权限（辅导员/admin 导入）。
    /**
     * 导入就业协议
     *
     * 读取工作簿除「总览/汇总」外的所有班级明细 Sheet，按学号匹配学生档案；
     * 同学生+年度+去向+单位+申请日期视为同一协议（更新），逐行独立事务。
     *
     * @param file         Excel 文件（multipart，字段名 file）
     * @param graduateYear 毕业年份（yyyy）
     * @return 统一返回体，data 为 {total, inserted, updated, skipped, fail, errors[]}
     */
    @SaCheckPermission("employment:import")
    @OperationLog(module = "就业升学", action = "导入协议")
    @PostMapping("/import")
    public Result<EmploymentImportResult> importExcel(@RequestParam("file") MultipartFile file,
                                                      @RequestParam String graduateYear,
                                                      HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[导入就业协议 文件={} 大小={}B year={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(),
                graduateYear, IPUtils.getClientIp(request));
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要导入的 Excel 文件");
        }
        try (InputStream inputStream = file.getInputStream()) {
            return Result.success(employmentService.importExcel(inputStream, graduateYear));
        }
    }

    // 权限：需登录且拥有 employment:import 权限（能导入的人才有必要拿到模板）。
    /**
     * 下载就业协议导入模板
     *
     * 生成「就业升学导入模板.xlsx」：一张「班级明细」Sheet（表头与导入识别一致）+ 一行示例数据。
     * 示例行学号固定为「例」，导入解析会按约定跳过，不会误入库。
     *
     * @return 无统一返回体：直接输出 Excel 文件流
     */
    @SaCheckPermission("employment:import")
    @GetMapping("/import-template")
    public void downloadImportTemplate(HttpServletResponse response) throws IOException {
        EmploymentDetailExport sample = new EmploymentDetailExport();
        sample.setSeq(1);
        sample.setClassName("（示例）软件工程1班");
        sample.setStudentNo("例");
        sample.setStudentName("张三（示例）");
        sample.setCompanyName("XX科技有限公司");
        sample.setEmployerNatureText(EmployerNature.ENTERPRISE.getText());
        sample.setAgreementTypeText(EmploymentAgreementType.EMPLOYED.getText());
        sample.setApplyDate("2026-01-10");
        sample.setStampDate("2026-01-15");
        sample.setTeacherName("李老师");
        sample.setRemark("示例行：导入时会自动跳过，可删除后按学号逐行填写");

        ExcelTemplateUtils.writeSingleSheet(response, "就业升学导入模板.xlsx", "班级明细",
                EmploymentDetailExport.class, List.of(sample), List.of());
    }

    // 权限：需登录且拥有 employment:export 权限（辅导员/书记/院长/admin 导出）。
    /**
     * 导出就业情况汇总
     *
     * Sheet1「总览」与 Excel 工作文件同结构（班级/班主任/班级人数/申请纸质就业协议数/
     * 网签完成数/个体工商户数量/网签完成百分比），其后每个班级一个明细 Sheet。
     *
     * @param query 导出筛选条件（URL 查询串）：graduateYear、agreementType、stage、keyword、
     *              filterCollegeId、filterClassId 等；忽略 pageNum/pageSize
     * @return 无统一返回体：直接输出 Excel 文件流，文件名「就业情况汇总.xlsx」
     */
    @SaCheckPermission("employment:export")
    @GetMapping("/export")
    public void export(@ModelAttribute EmploymentRecordQuery query,
                       HttpServletRequest request,
                       HttpServletResponse response) throws IOException {
        log.info("用户[{}] 请求[导出就业情况 条件={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));

        EmploymentOverviewVO overview = employmentService.overview(query);
        List<EmploymentDetailExport> detailRows = employmentService.buildDetailExports(query);
        Map<String, List<EmploymentDetailExport>> rowsByClass = new LinkedHashMap<>();
        for (EmploymentDetailExport row : detailRows) {
            rowsByClass.computeIfAbsent(row.getClassName(), key -> new ArrayList<>()).add(row);
        }

        List<EmploymentOverviewExport> overviewRows = new ArrayList<>();
        Set<String> overviewClasses = new LinkedHashSet<>();
        for (EmploymentClassOverviewVO row : overview.getRecords()) {
            overviewClasses.add(row.getClassName());
            overviewRows.add(toOverviewExport(row));
        }
        overviewRows.add(toOverviewExport(overview.getTotal()));

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encoded = URLEncoder.encode("就业情况汇总.xlsx", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encoded);

        try (var writer = EasyExcel.write(response.getOutputStream()).build()) {
            writer.write(overviewRows, EasyExcel.writerSheet(0, "总览")
                    .head(EmploymentOverviewExport.class).build());
            int sheetIndex = 1;
            Set<String> usedNames = new HashSet<>();
            usedNames.add("总览");
            for (EmploymentClassOverviewVO row : overview.getRecords()) {
                writer.write(rowsByClass.getOrDefault(row.getClassName(), List.of()),
                        EasyExcel.writerSheet(sheetIndex++, uniqueSheetName(row.getClassName(), usedNames))
                                .head(EmploymentDetailExport.class).build());
            }
            // 有明细但总览里没有的班级（如未分班记录）：补一个 Sheet，保证数据不丢
            for (Map.Entry<String, List<EmploymentDetailExport>> entry : rowsByClass.entrySet()) {
                if (overviewClasses.contains(entry.getKey())) continue;
                writer.write(entry.getValue(),
                        EasyExcel.writerSheet(sheetIndex++, uniqueSheetName(entry.getKey(), usedNames))
                                .head(EmploymentDetailExport.class).build());
            }
        }
    }

    private EmploymentOverviewExport toOverviewExport(EmploymentClassOverviewVO row) {
        EmploymentOverviewExport export = new EmploymentOverviewExport();
        export.setClassName(row.getClassName());
        export.setCounselorName(row.getCounselorName() != null ? row.getCounselorName() : "");
        export.setStudentCount(row.getStudentCount());
        export.setAppliedCount(row.getAppliedCount());
        export.setCompletedCount(row.getCompletedCount());
        export.setIndividualCount(row.getIndividualCount());
        export.setCompleteRate(String.format(Locale.ROOT, "%.2f%%", row.getCompleteRate() * 100));
        return export;
    }

    /** Excel Sheet 名：去掉 \ / ? * [ ] : 且不超过 31 字符，重名追加序号 */
    private String uniqueSheetName(String raw, Set<String> used) {
        String base = raw == null || raw.isBlank() ? "未分班" : raw.replaceAll("[\\\\/?*\\[\\]:]", "").trim();
        if (base.isEmpty()) base = "未分班";
        if (base.length() > 31) base = base.substring(0, 31);
        String name = base;
        int index = 2;
        while (!used.add(name)) {
            String suffix = "(" + index++ + ")";
            int keep = Math.min(base.length(), 31 - suffix.length());
            name = base.substring(0, keep) + suffix;
        }
        return name;
    }
}
