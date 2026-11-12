package com.kk.stumanager.modules.apartment.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.apartment.dto.LateReturnQuery;
import com.kk.stumanager.modules.apartment.dto.LateReturnSubmit;
import com.kk.stumanager.modules.apartment.service.LateReturnService;
import com.kk.stumanager.modules.apartment.vo.LateReturnClassVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnRecordVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnStudentVO;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.file.vo.FileUploadVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 晚归登记：小程序匿名登记 + Web 管理端查询。
 *
 * 【匿名边界】学生端无需登录（不校验身份），先选班级并填写姓名、学号匹配学生，
 * 姓名/班级/宿舍一律以服务端快照为准，不信任客户端回填。
 * 管理端列表仍走 apartment:late:list 权限。
 */
@Slf4j
@RestController
@RequestMapping("/apartment/late-return")
@RequiredArgsConstructor
public class LateReturnController {

    private final LateReturnService lateReturnService;
    private final FileService fileService;

    /** 小程序班级下拉（公开）：只返回有在读学生的班级。 */
    @GetMapping("/classes")
    public Result<List<LateReturnClassVO>> classes() {
        return Result.success(lateReturnService.classOptions());
    }

    /** 小程序按班级 + 姓名 + 学号查询学生信息（公开）：三者需同时命中，用于区分重名。 */
    @GetMapping("/student")
    public Result<LateReturnStudentVO> student(@RequestParam Long classId,
                                               @RequestParam String name,
                                               @RequestParam String studentNo) {
        return Result.success(lateReturnService.findStudentByClassAndNameAndNo(classId, name, studentNo));
    }

    /** 小程序上传图片/文件（公开）：仅白名单类型与大小上限由文件服务统一校验。 */
    @PostMapping("/upload")
    public Result<FileUploadVO> upload(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        log.info("晚归登记上传文件 name={} size={}, IP={}",
                file == null ? null : file.getOriginalFilename(),
                file == null ? 0 : file.getSize(),
                IPUtils.getClientIp(request));
        return Result.success(fileService.upload(file));
    }

    /** 小程序提交晚归登记（公开）。 */
    @PostMapping
    public Result<Long> submit(@RequestBody @Valid LateReturnSubmit dto, HttpServletRequest request) {
        String ip = IPUtils.getClientIp(request);
        log.info("晚归登记提交 studentNo={}, IP={}", dto.getStudentNo(), ip);
        return Result.success(lateReturnService.submit(dto, ip));
    }

    /** Web 管理端晚归记录分页（需 apartment:late:list）。 */
    @SaCheckPermission("apartment:late:list")
    @GetMapping("/page")
    public Result<PageResult<LateReturnRecordVO>> page(LateReturnQuery query) {
        return Result.success(lateReturnService.page(query));
    }
}
