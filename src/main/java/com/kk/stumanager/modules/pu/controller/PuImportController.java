package com.kk.stumanager.modules.pu.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.pu.dto.PuImportQuery;
import com.kk.stumanager.modules.pu.dto.PuImportReviewDTO;
import com.kk.stumanager.modules.pu.service.PuImportService;
import com.kk.stumanager.modules.pu.vo.PuImportVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * PU 截图导入（学生上传 → AI 识别 → 教师审核 → 综测取数）。
 *
 * 学生接口只认登录态并自动限定为本人；教师接口走 assess:pu:review 权限，
 * 数据范围由 Service 按学院/班级复核。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/pu/import")
public class PuImportController {

    private final PuImportService puImportService;

    public PuImportController(PuImportService puImportService) {
        this.puImportService = puImportService;
    }

    /**
     * 学生上传 PU 截图
     *
     * 上传后立即返回记录（status=0 待识别），后台异步识别；前端轮询详情接口看进度。
     * 每生每学年同时只允许一条待处理记录，识别失败/审核驳回后可重新上传。
     *
     * @param file         截图文件（jpg/jpeg/png，大小受 file.max-size 限制）
     * @param academicYear 截图所属学年（如 2026-2027，必须是具体学年）
     * @return 新建记录
     */
    @SaCheckLogin
    @OperationLog(module = "综合素质测评", action = "上传PU截图")
    @PostMapping
    public Result<PuImportVO> upload(@RequestParam("file") MultipartFile file,
                                     @RequestParam("academicYear") String academicYear,
                                     HttpServletRequest request) {
        log.info("用户[{}] 请求[上传PU截图 year={} size={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), academicYear,
                file == null ? 0 : file.getSize(), IPUtils.getClientIp(request));
        return Result.success(puImportService.upload(file, academicYear));
    }

    /**
     * 我的 PU 截图记录
     *
     * @param academicYear 学年（可空=全部学年）
     * @return 倒序记录列表（含分类明细与识别/审核状态）
     */
    @SaCheckLogin
    @GetMapping("/my")
    public Result<List<PuImportVO>> my(@RequestParam(required = false) String academicYear,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[我的PU截图 year={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), academicYear, IPUtils.getClientIp(request));
        return Result.success(puImportService.myList(academicYear));
    }

    /**
     * 单条记录详情（学生轮询识别进度）
     *
     * @param id 记录 ID
     * @return 记录详情；本人或数据范围内的审核教师可见
     */
    @SaCheckLogin
    @GetMapping("/{id}")
    public Result<PuImportVO> detail(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[PU截图详情 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(puImportService.detail(id));
    }

    /**
     * 教师审核列表
     *
     * @param query 学号/姓名关键字、学年、状态与分页参数
     * @return 分页记录；待审核排在前面
     */
    @SaCheckPermission("assess:pu:review")
    @GetMapping("/page")
    public Result<PageResult<PuImportVO>> page(@ModelAttribute PuImportQuery query,
                                               HttpServletRequest request) {
        log.info("用户[{}] 请求[PU识别审核列表 keyword={} year={} status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getKeyword(), query.getAcademicYear(),
                query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(puImportService.page(query));
    }

    /**
     * 审核通过（该记录成为综测 PU 数据源）
     *
     * @param id  记录 ID
     * @param dto 审核意见（可空）
     */
    @SaCheckPermission("assess:pu:review")
    @OperationLog(module = "综合素质测评", action = "通过PU截图")
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id,
                                @RequestBody(required = false) PuImportReviewDTO dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[通过PU截图 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        puImportService.approve(id, dto == null ? null : dto.getRemark());
        return Result.success();
    }

    /**
     * 审核驳回（必须填写原因，学生可据此重新截图）
     *
     * @param id  记录 ID
     * @param dto 审核意见（必填）
     */
    @SaCheckPermission("assess:pu:review")
    @OperationLog(module = "综合素质测评", action = "驳回PU截图")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id,
                               @RequestBody(required = false) PuImportReviewDTO dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[驳回PU截图 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        puImportService.reject(id, dto == null ? null : dto.getRemark());
        return Result.success();
    }
}