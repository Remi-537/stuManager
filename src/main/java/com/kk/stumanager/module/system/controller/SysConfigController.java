package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.ErrorCode;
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
import org.springframework.web.bind.annotation.ModelAttribute;   // GET 查询对象标注：文档工具按字段展开为 query 参数（Boot4 已移除 @ParameterObject）

import java.util.List;

/**
 * 系统维护/参数管理
 *
 * @module 学工管理系统
 *
 * 系统参数分页查询、详情、按 key 读取、新增、修改、删除。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/system/config")
public class SysConfigController {

    private final SysConfigService sysConfigService;

    public SysConfigController(SysConfigService sysConfigService) {
        this.sysConfigService = sysConfigService;
    }

    /**
     * 分页查询系统参数
     *
     * 权限要求：需登录且拥有 system:config:list 权限。
     *
     * @param query 查询条件：keyword（可空，参数键/值模糊匹配）、pageNum（可空，默认 1）、
     *              pageSize（可空，默认 10，上限 100）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 {@code SysConfigVO} 列表
     *         （id/configKey/configValue/remark/createTime；按 id 升序）
     * @apiNote GET /system/config/page（需登录且拥有 system:config:list 权限）
     */
    @SaCheckPermission("system:config:list")
    @GetMapping("/page")
    public Result<PageResult<SysConfigVO>> page(@ModelAttribute SysConfigQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询系统参数 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysConfig> page = sysConfigService.page(query);
        List<SysConfigVO> records = page.getRecords().stream().map(SysConfigVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询系统参数
     *
     * 权限要求：需登录且拥有 system:config:list 权限。
     *
     * @param id 参数 ID（路径参数，最小 1）
     * @return 统一返回体，data 为 {@code SysConfigVO}（id/configKey/configValue/remark/createTime）；不存在时 code=404
     * @apiNote GET /system/config/{id}（需登录且拥有 system:config:list 权限）
     */
    @SaCheckPermission("system:config:list")
    @GetMapping("/{id}")
    public Result<SysConfigVO> getById(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询系统参数详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysConfigVO.from(sysConfigService.findById(id)));
    }

    /**
     * 按参数键读取参数值
     *
     * 权限要求：仅需登录（前端展示系统名称/默认页大小等配置）。
     *
     * @param configKey 参数键（路径参数，必填，如 system.name）
     * @return 统一返回体，data 为 {@code SysConfigVO}（id/configKey/configValue/remark/createTime）；参数不存在时 code=404
     * @apiNote GET /system/config/value/{configKey}（需登录）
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
     * 权限要求：需登录且拥有 system:config:add 权限。
     *
     * @param dto 参数入参 {@code SysConfigCreate}：configKey 参数键（必填，2~50 位，全局唯一）、
     *            configValue 参数值（必填，允许空字符串）、remark 备注（可空）
     * @return 统一返回体，data 为新参数 ID；键已存在时 code=400
     * @apiNote POST /system/config（需登录且拥有 system:config:add 权限）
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
     * 权限要求：需登录且拥有 system:config:update 权限。参数键不可修改。
     *
     * @param id  参数 ID（路径参数，最小 1）
     * @param dto 参数入参 {@code SysConfigCreate}：configValue/remark 生效；configKey 仍需按 2~50 位校验传入，但不参与更新
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /system/config/{id}（需登录且拥有 system:config:update 权限）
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
     * 权限要求：需登录且拥有 system:config:delete 权限。
     *
     * @param id 参数 ID（路径参数，最小 1）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /system/config/{id}（需登录且拥有 system:config:delete 权限）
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