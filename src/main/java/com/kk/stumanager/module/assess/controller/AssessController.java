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
 * 综合素质测评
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
     * 指标树（两级：维度→叶子）。
     *
     * 权限要求：需登录且拥有 assess:scheme:list 权限（页面基础数据）。
     *
     * @return 统一返回体，data 为树形列表（一级维度含 children 叶子）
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
     * 新建/编辑指标（id null=新建；level 由 parentId 推导）。
     *
     * 权限要求：需登录且拥有 assess:indicator:manage 权限（院长）。
     *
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
     * 删除指标（被方案引用或有子指标禁止删除）。
     *
     * 权限要求：需登录且拥有 assess:indicator:manage 权限（院长）。
     *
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
     * 方案分页（全院统一，无数据范围）。
     *
     * 权限要求：需登录且拥有 assess:scheme:list 权限。
     *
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
     * 建方案（初始=草稿）+ 批量落权重。
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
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
     * 编辑方案（仅草稿：清旧权重重建）。
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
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
     * 方案权重明细（编辑回显 / 详情展示）。
     *
     * 权限要求：需登录且拥有 assess:scheme:list 权限。
     *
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
     * 启用方案（草稿→启用；权重和=100 + 截止日在未来）。
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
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
     * 计算总分与排名（启用态+已截止；清旧全量重算，事务包裹）。
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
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
     * 锁定方案（启用→锁定；须已计算；锁定后禁止打分/重算）。
     *
     * 权限要求：需登录且拥有 assess:scheme:manage 权限（院长）。
     *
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
     * 打分模板下载（Excel：学号/姓名/指标编码/评分人类型/分值/备注）
     *
     * 权限要求：需登录且拥有 assess:record:add 权限。
     *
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
     * 打分模板导入（按学号+指标编码逐行 upsert；坏行只记错误不影响好行）
     *
     * 权限要求：需登录且拥有 assess:record:add 权限（辅导员/学生管理员；院长/管理员兜底）。
     *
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
     * 打分提交（upsert：窗口期内可重评）。
     *
     * 权限要求：需登录且拥有 assess:record:add 权限（学生自评 / 辅导员 / 学生管理员）；
     * 纯学生角色只能提交自评（scorerType=1）。
     *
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
     * 打分面板回显（某方案+某学生已有评分；学生只能查本人、教师按范围）。
     *
     * 权限要求：需登录且拥有 assess:record:add 权限。
     *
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
     * 结果分页（数据权限：dean/书记本院、辅导员本班、学生本人且仅已发布）。
     *
     * 权限要求：需登录且拥有 assess:result:list 权限。
     *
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
     * 发布结果（0→1，方案级批量；学生对本人可见自此开始）。
     *
     * 权限要求：需登录且拥有 assess:result:publish 权限（书记/院长）。
     *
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
     * 公示结果（1→2，方案级批量；终态）。
     *
     * 权限要求：需登录且拥有 assess:result:publish 权限（书记/院长）。
     *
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
