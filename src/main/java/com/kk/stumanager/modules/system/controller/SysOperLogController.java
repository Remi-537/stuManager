package com.kk.stumanager.modules.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.system.dto.SysOperLogQuery;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import com.kk.stumanager.modules.system.service.SysOperLogService;
import com.kk.stumanager.modules.system.vo.AuditStatsVO;
import com.kk.stumanager.modules.system.vo.SysOperLogVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ModelAttribute;   // GET 查询对象标注：文档工具按字段展开为 query 参数（Boot4 已移除 @ParameterObject）

import java.util.List;

/** 日志管理 */
@Slf4j
@RestController
@RequestMapping("/system/operlog")
public class SysOperLogController {

    private final SysOperLogService sysOperLogService;

    public SysOperLogController(SysOperLogService sysOperLogService) {
        this.sysOperLogService = sysOperLogService;
    }

    @SaCheckPermission("system:operlog:list")
    @GetMapping("/statistics")
    public Result<AuditStatsVO> statistics(@RequestParam(defaultValue = "24h") String range,
                                          @RequestParam(defaultValue = "false") boolean loginOnly,
                                          @RequestParam(defaultValue = "false") boolean operationOnly) {
        return Result.success(sysOperLogService.statistics(range, loginOnly, operationOnly));
    }

    // 权限：需登录且拥有 system:operlog:list 权限。
    /**
     * 分页查询操作日志
     *
     * @param query 查询条件：keyword（可空，模块/动作/操作人模糊匹配）、pageNum（可空，默认 1）、
     *              pageSize（可空，默认 10，上限 100）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 `SysOperLogVO` 列表
     *         （id/userId/username/module/action/method/params/ip/result/errorMsg/costTime/createTime；
     *         result=1 成功 0 失败，costTime 单位毫秒，按 id 倒序（最新在前））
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
