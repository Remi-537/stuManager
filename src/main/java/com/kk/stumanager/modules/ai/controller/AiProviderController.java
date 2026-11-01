package com.kk.stumanager.modules.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.ai.dto.AiProviderSaveDTO;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.vo.AiProviderOptionVO;
import com.kk.stumanager.modules.ai.vo.AiProviderVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模型调用管理（系统管理 → 模型管理）。
 *
 * 【权限】增删改查分别对应 ai:model:* 权限点，只授予 admin；
 * 对话面板的模型下拉走 /options，仅要求登录（不暴露密钥，也不涉及配置修改）。
 */
@RestController
@RequestMapping("/ai/providers")
public class AiProviderController {

    private final AiProviderService providerService;

    public AiProviderController(AiProviderService providerService) {
        this.providerService = providerService;
    }

    @SaCheckPermission("ai:model:list")
    @GetMapping
    public Result<List<AiProviderVO>> list(@RequestParam(value = "kind", required = false) String kind) {
        return Result.success(providerService.list(kind));
    }

    /** 对话面板下拉：登录即可，用于切换模型与初始化思考等级 */
    @SaCheckLogin
    @GetMapping("/options")
    public Result<List<AiProviderOptionVO>> options() {
        return Result.success(providerService.options());
    }

    @SaCheckPermission("ai:model:add")
    @OperationLog(module = "AI模型", action = "新增模型配置")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody AiProviderSaveDTO dto) {
        return Result.success(providerService.create(dto));
    }

    @SaCheckPermission("ai:model:update")
    @OperationLog(module = "AI模型", action = "修改模型配置")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AiProviderSaveDTO dto) {
        providerService.update(id, dto);
        return Result.success();
    }

    @SaCheckPermission("ai:model:delete")
    @OperationLog(module = "AI模型", action = "删除模型配置")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        providerService.delete(id);
        return Result.success();
    }
}
