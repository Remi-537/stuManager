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
import org.springframework.web.bind.annotation.ModelAttribute;   // GET 查询对象标注：文档工具按字段展开为 query 参数（Boot4 已移除 @ParameterObject）

import java.util.List;

/**
 * 系统维护/日志管理
 *
 * @module 学工管理系统
 *
 * <p>操作日志分页查询（只读数据）。日志由 AOP 切面自动写入。</p>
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
     * <p>权限要求：需登录且拥有 system:operlog:list 权限。</p>
     *
     * @param query 查询条件：keyword（模块/动作/操作人模糊）、pageNum（页码）、pageSize（每页条数）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 {@code SysOperLogVO} 列表
     *         （操作人/模块/动作/参数摘要/IP/耗时/成败，按时间倒序）
     * @apiNote GET /api/system/operlog/page（需登录且拥有 system:operlog:list 权限）
     */
    @SaCheckPermission("system:operlog:list")
    @GetMapping("/page")
    public Result<PageResult<SysOperLogVO>> page(@ModelAttribute SysOperLogQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询操作日志 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysOperLog> page = sysOperLogService.page(query);
        List<SysOperLogVO> records = page.getRecords().stream().map(SysOperLogVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }
}
