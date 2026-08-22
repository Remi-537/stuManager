package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysOperLogQuery;
import com.kk.stumanager.module.system.entity.SysOperLog;
import com.kk.stumanager.module.system.service.SysOperLogService;
import com.kk.stumanager.module.system.vo.SysOperLogVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 操作日志接口（只读：分页查询）。
 */
@Slf4j
@RestController
@RequestMapping("/api/system/operlog")
public class SysOperLogController {

    private final SysOperLogService sysOperLogService;

    public SysOperLogController(SysOperLogService sysOperLogService) {
        this.sysOperLogService = sysOperLogService;
    }

    /**
     * 分页查询操作日志
     *
     * @param query 查询条件：keyword + 分页参数
     * @return 统一返回体，data 为分页结果
     * @apiNote GET /api/system/operlog/page（需拥有 system:operlog:list 权限）
     */
    @SaCheckPermission("system:operlog:list")
    @GetMapping("/page")
    public Result<PageResult<SysOperLogVO>> page(SysOperLogQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询操作日志 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysOperLog> page = sysOperLogService.page(query);
        List<SysOperLogVO> records = page.getRecords().stream().map(SysOperLogVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }
}
