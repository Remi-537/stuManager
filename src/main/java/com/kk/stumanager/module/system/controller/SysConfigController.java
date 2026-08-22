package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.kk.stumanager.common.result.ErrorCode;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysConfigCreate;
import com.kk.stumanager.module.system.dto.SysConfigQuery;
import com.kk.stumanager.module.system.entity.SysConfig;
import com.kk.stumanager.module.system.service.SysConfigService;
import com.kk.stumanager.module.system.vo.SysConfigVO;
import jakarta.servlet.http.HttpServletRequest;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统参数接口
 *
 * <p>管理端点需权限点；公开读取端点仅要求登录（前端展示系统名称/默认页大小会调它）。</p>
 */
@Slf4j
@Validated   // 让 @Min(1) 等路径参数校验生效
@RestController
@RequestMapping("/api/system/config")
public class SysConfigController {

    private final SysConfigService sysConfigService;

    public SysConfigController(SysConfigService sysConfigService) {
        this.sysConfigService = sysConfigService;
    }

    /**
     * 分页查询系统参数
     *
     * @param query 查询条件：keyword + 分页参数
     * @return 统一返回体，data 为分页结果
     * @apiNote GET /api/system/config/page（需拥有 system:config:list 权限）
     */
    @SaCheckPermission("system:config:list")
    @GetMapping("/page")
    public Result<PageResult<SysConfigVO>> page(SysConfigQuery query, HttpServletRequest request) {
        // 日志：谁 + 做了什么 + 从哪来（全项目日志规范）
        log.info("用户[{}] 请求[分页查询系统参数 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysConfig> page = sysConfigService.page(query);
        // 实体 -> VO：出网前必须经 VO（脱敏/裁剪的惯例，此处字段全公开但保持一致）
        List<SysConfigVO> records = page.getRecords().stream().map(SysConfigVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询系统参数
     *
     * @param id 参数 ID
     * @return 统一返回体
     * @apiNote GET /api/system/config/{id}（需拥有 system:config:list 权限）
     */
    @SaCheckPermission("system:config:list")
    @GetMapping("/{id}")
    public Result<SysConfigVO> getById(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询系统参数详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysConfigVO.from(sysConfigService.findById(id)));
    }

    /**
     * 按参数键读取（公开：前端展示系统名称 / 默认页大小等）
     *
     * @param configKey 参数键，如 system.name
     * @return 统一返回体，data 为参数对象；不存在时 code=404
     * @apiNote GET /api/system/config/value/{configKey}（需登录）
     */
    @SaCheckLogin
    @GetMapping("/value/{configKey}")
    public Result<SysConfigVO> getByKey(@PathVariable String configKey, HttpServletRequest request) {
        log.info("用户[{}] 请求[读取系统参数 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), configKey, IPUtils.getClientIp(request));
        SysConfig config = sysConfigService.findByKey(configKey);
        if (config == null) {
            return Result.error(ErrorCode.NOT_FOUND.getCode(), "参数不存在: " + configKey);
        }
        return Result.success(SysConfigVO.from(config));
    }

    /**
     * 新增系统参数
     *
     * @param dto 参数入参（键 + 值）
     * @return 统一返回体，data 为新参数 ID
     * @apiNote POST /api/system/config（需拥有 system:config:add 权限）
     */
    @SaCheckPermission("system:config:add")
    @OperationLog(module = "系统参数", action = "新增参数")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysConfigCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增系统参数 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getConfigKey(), IPUtils.getClientIp(request));
        return Result.success(sysConfigService.create(dto));
    }

    /**
     * 修改系统参数
     *
     * @param id  参数 ID
     * @param dto 参数入参（configKey 不可修改）
     * @return 统一返回体
     * @apiNote PUT /api/system/config/{id}（需拥有 system:config:update 权限）
     */
    @SaCheckPermission("system:config:update")
    @OperationLog(module = "系统参数", action = "修改参数")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id, @RequestBody @Valid SysConfigCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改系统参数 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysConfigService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除系统参数
     *
     * @param id 参数 ID
     * @return 统一返回体
     * @apiNote DELETE /api/system/config/{id}（需拥有 system:config:delete 权限）
     */
    @SaCheckPermission("system:config:delete")
    @OperationLog(module = "系统参数", action = "删除参数")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除系统参数 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysConfigService.delete(id);
        return Result.success();
    }
}
