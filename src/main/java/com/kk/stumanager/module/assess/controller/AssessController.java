package com.kk.stumanager.module.assess.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.assess.dto.AssessIndicatorCreate;
import com.kk.stumanager.module.assess.dto.AssessImportResult;
import com.kk.stumanager.module.assess.dto.AssessRecordCreate;
import com.kk.stumanager.module.assess.dto.AssessRecordImport;
import com.kk.stumanager.module.assess.dto.AssessResultQuery;
import com.kk.stumanager.module.assess.dto.AssessSchemeCreate;
import com.kk.stumanager.module.assess.dto.AssessSchemeQuery;
import com.kk.stumanager.module.assess.entity.AssessRecord;
import com.kk.stumanager.module.assess.service.AssessService;
import com.kk.stumanager.module.assess.vo.AssessIndicatorVO;
import com.kk.stumanager.module.assess.vo.AssessResultVO;
import com.kk.stumanager.module.assess.vo.AssessSchemeVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
 * 综合素质测评/测评方案
 *
 * @module 学工管理系统
 *
 * <p>指标库（树形维护）、测评方案（权重配置/状态机）、打分（三类评分人 upsert）、
 * 计算与排名（BigDecimal + 同分并列）、结果发布公示。
 * 完整 URL = {context-path}/assess/...（dev=/api-dev，prod=/api）。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/assess")
public class AssessController {

    private final AssessService assessService;

    public AssessController(AssessService assessService) {
        this.assessService = assessService;
    }

    // ===== 指标库 =====

    /**
     * 查询指标树（两级：维度→叶子）。
     *
     * 权限要求：需登录且拥有 assess:scheme:list 权限（页面基础数据）。
     *
     * @return 统一返回体，data 为指标树列表（一级维度 AssessIndicatorVO 含 children 叶子）
     * @apiNote GET /assess/indicator/tree（需登录且拥有 assess:scheme:list 权限）
     */
    @SaCheckPermission("assess:scheme:list")
    @GetMapping("/indicator/tree")
    public Result<List<AssessIndicatorVO>> indicatorTree(HttpServletRequest request) {
        log.info("用户[{}] 请求[指标树], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(assessService.indicatorTree());
    }

    /**
     * 新建或编辑指标（id 为空=新建；level 由 parentId 推导）
     *
     * 权限要求：需登录且拥有 assess:indicator:manage 权限（院长）。
     *
     * @param dto 指标入参（JSON 请求体，必填）：id 指标ID（新建时为空）、
     *            parentId 父指标ID（必填，0=一级维度，其余=二级叶子）、
     *            name 指标名称（必填，≤100 字）、code 指标编码（必填，≤50 字，须唯一）、
     *            maxScore 满分（必填，大于 0，仅叶子生效）、sort 排序号（可空）
     * @return 统一返回体，data 为指标 ID（新建=新ID；编辑=原ID）
     * @apiNote POST /assess/indicator（需登录且拥有 assess:indicator:manage 权限）
     */
    @SaCheckPermission("assess:indicator:manage")
    @OperationLog(module = "综合素质测评", action = "维护指标")
    @PostMapping("/indicator")
    public Result<Long> indicatorSave(@RequestBody @Valid AssessIndicatorCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[保存指标 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getName(), IPUtils.getClientIp(request));
        return Result.success(assessService.indicatorSave(dto));
    }

    /**
     * 删除指标（被方案引用或有子指标禁止删除）
     *
     * 权限要求：需登录且拥有 assess:indicator:manage 权限（院长）。
     *
     * @param id 指标 ID（路径参数，必填，≥1；须为叶子指标且未被方案引用）
     * @return 统一返回体（data 恒为 null）；不存在/有子指标/被方案引用 code=400
     * @apiNote DELETE /assess/indicator/{id}（需登录且拥有 assess:indicator:manage 权限）
     */
    @SaCheckPermission("assess:indicator:manage")
    @OperationLog(module = "综合素质测评", action = "删除指标")
    @DeleteMapping("/indicator/{id}")
    public Result<Void> indicatorDelete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除指标 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.indicatorDelete(id);
        return Result.success();
    }

    // ===== 测评方案 =====

    /**
     * 分页查询测评方案（全院统一，无数据范围）
     *
     * 权限要求：需登录且拥有 assess:scheme:list 权限。
     *
     * @param query 查询条件（URL 查询串，全部可空）：name 方案名称模糊、academicYear 学年（如 2025-2026）、
     *              term 学期 1上 2下、status 状态 0草稿 1启用 2锁定、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 AssessSchemeVO（含学年/学期/状态/起止日期）
     * @apiNote GET /assess/scheme/page?status=1&pageNum=1&pageSize=10（需登录且拥有 assess:scheme:list 权限）
     */
    @SaCheckPermission("assess:scheme:list")
    @GetMapping("/scheme/page")
    public Result<PageResult<AssessSchemeVO>> schemePage(@org.springframework.web.bind.annotation.ModelAttribute AssessSchemeQuery query,
                                                          HttpServletRequest request) {
        log.info("用户[{}] 请求[方案分页 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(assessService.schemePage(query));
    }

    /**
     * 新建测评方案（初始为草稿）+ 批量落权重
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
     * @param dto 方案入参（JSON 请求体，必填）：name 方案名称（必填，≤100 字）、
     *            academicYear 学年（必填，如 2025-2026）、term 学期 1上 2下（必填）、
     *            startDate 打分开始日期（必填，yyyy-MM-dd）、endDate 打分截止日期（必填，yyyy-MM-dd）、
     *            indicators 指标权重列表（必填，至少一项；每项 indicatorId 叶子指标ID + weight 权重，须大于 0）
     * @return 统一返回体，data 为新方案 ID（Long）
     * @apiNote POST /assess/scheme（需登录且拥有 assess:scheme:manage 权限）
     */
    @SaCheckPermission("assess:scheme:manage")
    @OperationLog(module = "综合素质测评", action = "创建测评方案")
    @PostMapping("/scheme")
    public Result<Long> schemeCreate(@RequestBody @Valid AssessSchemeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[创建测评方案 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getName(), IPUtils.getClientIp(request));
        return Result.success(assessService.schemeCreate(dto));
    }

    /**
     * 编辑测评方案（仅草稿可改：清旧权重重建）
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
     * @param id  方案 ID（路径参数，必填，≥1；须为草稿态）
     * @param dto 方案入参（JSON 请求体，必填，字段同新建）：name、academicYear、term、startDate、
     *            endDate、indicators 指标权重列表（整批替换，不能为空）
     * @return 统一返回体（data 恒为 null）；方案不存在/非草稿 code=400
     * @apiNote PUT /assess/scheme/{id}（需登录且拥有 assess:scheme:manage 权限）
     */
    @SaCheckPermission("assess:scheme:manage")
    @OperationLog(module = "综合素质测评", action = "编辑测评方案")
    @PutMapping("/scheme/{id}")
    public Result<Void> schemeUpdate(@PathVariable @Min(1) Long id,
                                     @RequestBody @Valid AssessSchemeCreate dto,
                                     HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑测评方案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.schemeUpdate(id, dto);
        return Result.success();
    }

    /**
     * 查询方案权重明细（编辑回显 / 详情展示）
     *
     * 权限要求：需登录且拥有 assess:scheme:list 权限。
     *
     * @param id 方案 ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为权重行列表（AssessSchemeVO.IndicatorWeightVO：指标ID/名称/编码/权重）
     * @apiNote GET /assess/scheme/{id}/indicators（需登录且拥有 assess:scheme:list 权限）
     */
    @SaCheckPermission("assess:scheme:list")
    @GetMapping("/scheme/{id}/indicators")
    public Result<List<AssessSchemeVO.IndicatorWeightVO>> schemeIndicators(@PathVariable @Min(1) Long id,
                                                                           HttpServletRequest request) {
        log.info("用户[{}] 请求[方案权重明细 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(assessService.schemeIndicators(id));
    }

    /**
     * 启用测评方案（草稿→启用；要求权重和=100 且截止日在未来）
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
     * @param id 方案 ID（路径参数，必填，≥1；须为草稿态）
     * @return 统一返回体（data 恒为 null）；非草稿/权重和≠100/截止日已过 code=400
     * @apiNote PUT /assess/scheme/{id}/enable（需登录且拥有 assess:scheme:manage 权限）
     */
    @SaCheckPermission("assess:scheme:manage")
    @OperationLog(module = "综合素质测评", action = "启用测评方案")
    @PutMapping("/scheme/{id}/enable")
    public Result<Void> schemeEnable(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[启用测评方案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.schemeEnable(id);
        return Result.success();
    }

    /**
     * 计算测评总分与排名（启用态且已截止；清旧全量重算，事务包裹）
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
     * @param id 方案 ID（路径参数，必填，≥1；须为启用态且打分已截止）
     * @return 统一返回体（data 恒为 null）；状态不符/未截止 code=400
     * @apiNote PUT /assess/scheme/{id}/calculate（需登录且拥有 assess:scheme:manage 权限）
     */
    @SaCheckPermission("assess:scheme:manage")
    @OperationLog(module = "综合素质测评", action = "计算测评结果")
    @PutMapping("/scheme/{id}/calculate")
    public Result<Void> schemeCalculate(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[计算测评结果 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.schemeCalculate(id);
        return Result.success();
    }

    /**
     * 锁定测评方案（启用→锁定；须已计算；锁定后禁止打分/重算）
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
     * @param id 方案 ID（路径参数，必填，≥1；须为启用态且已计算）
     * @return 统一返回体（data 恒为 null）；未计算/状态不符 code=400
     * @apiNote PUT /assess/scheme/{id}/lock（需登录且拥有 assess:scheme:manage 权限）
     */
    @SaCheckPermission("assess:scheme:manage")
    @OperationLog(module = "综合素质测评", action = "锁定测评方案")
    @PutMapping("/scheme/{id}/lock")
    public Result<Void> schemeLock(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[锁定测评方案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.schemeLock(id);
        return Result.success();
    }

    // ===== 打分 =====

    /**
     * 下载打分导入模板（Excel：学号/姓名/指标编码/评分人类型/分值/备注）
     *
     * 权限要求：需登录且拥有 assess:record:add 权限。
     *
     * @return 文件流写入响应，data 恒为 null（无统一返回体）。响应 Content-Type =
     *         application/vnd.openxmlformats-officedocument.spreadsheetml.sheet，
     *         附件名「综测打分导入模板.xlsx」，内容为仅含表头的空模板
     * @apiNote GET /assess/record/import-template（需登录且拥有 assess:record:add 权限）
     */
    @SaCheckPermission("assess:record:add")
    @GetMapping("/record/import-template")
    public void importTemplate(HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("综测打分导入模板", StandardCharsets.UTF_8);
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), AssessRecordImport.class).sheet("打分导入").doWrite(List.of());
    }

    /**
     * 导入打分数据（Excel 按 学号+指标编码 逐行 upsert；坏行只记错误不影响好行）
     *
     * 权限要求：需登录且拥有 assess:record:add 权限（辅导员/学生管理员；院长/管理员兜底）。
     *
     * @param schemeId 测评方案 ID（表单参数，必填，≥1；须为启用中且处于打分窗口期内）
     * @param file     打分 Excel 文件（multipart/form-data 文件字段，必填；列顺序：学号/姓名/指标编码/
     *                 评分人类型/分值/备注，评分人类型支持中文「自评/班评/辅导员评」或数字 1/2/3）
     * @return 统一返回体，data 为导入结果 AssessImportResult：total 总行数 / success 成功行数 /
     *         fail 失败行数 / errors 错误明细（行号 + 原因）
     * @apiNote POST /assess/record/import?schemeId=1（multipart/form-data，file=Excel）
     */
    @SaCheckPermission("assess:record:add")
    @OperationLog(module = "综合素质测评", action = "导入打分")
    @PostMapping("/record/import")
    public Result<AssessImportResult> importRecords(@RequestParam @Min(1) Long schemeId,
                                                    @RequestParam("file") MultipartFile file,
                                                    HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[导入打分 scheme={} file={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), schemeId, file.getOriginalFilename(),
                IPUtils.getClientIp(request));
        return Result.success(assessService.importRecords(schemeId, file.getInputStream()));
    }

    /**
     * 提交打分（upsert：窗口期内可重评）
     *
     * 权限要求：需登录且拥有 assess:record:add 权限（学生自评 / 辅导员 / 学生管理员）；
     * 纯学生角色只能提交自评（scorerType=1）。
     *
     * @param dto 打分入参（JSON 请求体，必填）：schemeId 方案ID（必填）、studentId 学生档案ID（必填）、
     *            indicatorId 叶子指标ID（必填）、scorerType 评分人类型 1自评 2班评 3辅导员评（必填）、
     *            score 分值（必填，≥0 且不超过指标满分）、remark 评分备注（可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；不在窗口期/越权/指标不属于方案 code=400
     * @apiNote POST /assess/record（需登录且拥有 assess:record:add 权限）
     */
    @SaCheckPermission("assess:record:add")
    @OperationLog(module = "综合素质测评", action = "打分")
    @PostMapping("/record")
    public Result<Void> scoreSubmit(@RequestBody @Valid AssessRecordCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[打分 scheme={} student={} indicator={} type={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getSchemeId(), dto.getStudentId(),
                dto.getIndicatorId(), dto.getScorerType(), IPUtils.getClientIp(request));
        assessService.scoreSubmit(dto);
        return Result.success();
    }

    /**
     * 查询打分面板回显（某方案+某学生已有评分；学生只能查本人、教师按数据范围）
     *
     * 权限要求：需登录且拥有 assess:record:add 权限。
     *
     * @param schemeId  测评方案 ID（查询参数，必填，≥1）
     * @param studentId 学生档案 ID（查询参数，必填，≥1）
     * @return 统一返回体，data 为打分记录列表（AssessRecord：指标ID/评分人类型/分值/备注，无记录时为空数组）
     * @apiNote GET /assess/record/panel?schemeId=1&studentId=2（需登录且拥有 assess:record:add 权限）
     */
    @SaCheckPermission("assess:record:add")
    @GetMapping("/record/panel")
    public Result<List<AssessRecord>> recordPanel(@RequestParam @Min(1) Long schemeId,
                                                  @RequestParam @Min(1) Long studentId,
                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[打分面板 scheme={} student={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), schemeId, studentId, IPUtils.getClientIp(request));
        return Result.success(assessService.recordPanel(schemeId, studentId));
    }

    // ===== 结果 =====

    /**
     * 分页查询测评结果（数据权限：dean/书记本院、辅导员本班、学生本人且仅已发布）
     *
     * 权限要求：需登录且拥有 assess:result:list 权限。
     *
     * @param query 查询条件（URL 查询串）：schemeId 方案ID（必填）、keyword 学生姓名模糊（可空）、
     *              filterCollegeId 学院筛选（可空）、filterClassId 班级筛选（可空）、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 AssessResultVO（总分/排名/各指标得分）
     * @apiNote GET /assess/result/page?schemeId=1&pageNum=1&pageSize=10（需登录且拥有 assess:result:list 权限）
     */
    @SaCheckPermission("assess:result:list")
    @GetMapping("/result/page")
    public Result<PageResult<AssessResultVO>> resultPage(@org.springframework.web.bind.annotation.ModelAttribute AssessResultQuery query,
                                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[测评结果分页 scheme={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getSchemeId(), IPUtils.getClientIp(request));
        return Result.success(assessService.resultPage(query));
    }

    /**
     * 发布测评结果（0→1，方案级批量；学生对本人可见自此开始）
     *
     * 权限要求：需登录且拥有 assess:result:publish 权限（书记/院长）。
     *
     * @param id 方案 ID（路径参数，必填，≥1；结果须已计算）
     * @return 统一返回体（data 恒为 null）；未计算/状态不符 code=400
     * @apiNote PUT /assess/scheme/{id}/publish（需登录且拥有 assess:result:publish 权限）
     */
    @SaCheckPermission("assess:result:publish")
    @OperationLog(module = "综合素质测评", action = "发布测评结果")
    @PutMapping("/scheme/{id}/publish")
    public Result<Void> resultPublish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布测评结果 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.resultPublish(id);
        return Result.success();
    }

    /**
     * 公示测评结果（1→2，方案级批量；终态）
     *
     * 权限要求：需登录且拥有 assess:result:publish 权限（书记/院长）。
     *
     * @param id 方案 ID（路径参数，必填，≥1；结果须已发布）
     * @return 统一返回体（data 恒为 null）；未发布/状态不符 code=400
     * @apiNote PUT /assess/scheme/{id}/publicize（需登录且拥有 assess:result:publish 权限）
     */
    @SaCheckPermission("assess:result:publish")
    @OperationLog(module = "综合素质测评", action = "公示测评结果")
    @PutMapping("/scheme/{id}/publicize")
    public Result<Void> resultPublicize(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[公示测评结果 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        assessService.resultPublicize(id);
        return Result.success();
    }
}
