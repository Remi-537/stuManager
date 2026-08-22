package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysDictDataCreate;
import com.kk.stumanager.module.system.dto.SysDictDataQuery;
import com.kk.stumanager.module.system.entity.SysDictData;
import com.kk.stumanager.module.system.service.SysDictDataService;
import com.kk.stumanager.module.system.vo.SysDictDataVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import lombok.extern.slf4j.Slf4j;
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
 * 字典数据接口。
 *
 * <p>管理端点（增删改查）需对应权限点；
 * 下拉端点 options 仅要求登录——所有角色的表单下拉共用它。</p>
 */
@Slf4j
@Validated   // 开启 @Min(1) 等路径参数校验
@RestController
@RequestMapping("/api/system/dict/data")
public class SysDictDataController {

    private final SysDictDataService sysDictDataService;

    public SysDictDataController(SysDictDataService sysDictDataService) {
        this.sysDictDataService = sysDictDataService;
    }

    /**
     * 分页查询字典数据
     *
     * @param query 查询条件：dictCode + keyword + 分页参数
     * @return 统一返回体，data 为分页结果
     * @apiNote GET /api/system/dict/data/page?dictCode=gender（需拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/page")
    public Result<PageResult<SysDictDataVO>> page(SysDictDataQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询字典数据 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysDictData> page = sysDictDataService.page(query);                  // ① 业务分页查询
        List<SysDictDataVO> records = page.getRecords().stream()                        // ② 实体 → VO
                .map(SysDictDataVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));               // ③ 统一返回体
    }

    /**
     * 按 ID 查询字典数据
     *
     * @param id 数据 ID
     * @return 统一返回体
     * @apiNote GET /api/system/dict/data/{id}（需拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/{id}")
    public Result<SysDictDataVO> getById(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询字典数据详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysDictDataVO.from(sysDictDataService.findById(id)));
    }

    /**
     * 新增字典数据
     *
     * @param dto 数据入参（编码 + 标签 + 值）
     * @return 统一返回体，data 为新数据 ID
     * @apiNote POST /api/system/dict/data（需拥有 system:dict:add 权限）
     */
    @SaCheckPermission("system:dict:add")
    @OperationLog(module = "字典管理", action = "新增字典数据")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysDictDataCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增字典数据 {}//{}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getDictCode(), dto.getDictValue(), IPUtils.getClientIp(request));
        return Result.success(sysDictDataService.create(dto));                          // 同编码值唯一查重在 Service
    }

    /**
     * 修改字典数据
     *
     * @param id  数据 ID
     * @param dto 数据入参（dictCode/dictValue 不可修改）
     * @return 统一返回体
     * @apiNote PUT /api/system/dict/data/{id}（需拥有 system:dict:update 权限）
     */
    @SaCheckPermission("system:dict:update")
    @OperationLog(module = "字典管理", action = "修改字典数据")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id, @RequestBody @Valid SysDictDataCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改字典数据 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictDataService.update(id, dto);                                              // dictValue 不可变（Service 契约）
        return Result.success();
    }

    /**
     * 删除字典数据
     *
     * @param id 数据 ID
     * @return 统一返回体
     * @apiNote DELETE /api/system/dict/data/{id}（需拥有 system:dict:delete 权限）
     */
    @SaCheckPermission("system:dict:delete")
    @OperationLog(module = "字典管理", action = "删除字典数据")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除字典数据 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictDataService.delete(id);
        return Result.success();
    }

    /**
     * 下拉接口（★ 所有模块的表单下拉共用：只要登录，不要权限）
     *
     * @param dictCode 字典类型编码，如 gender
     * @return 统一返回体，data 为 label/value 数组（按 sort 排序，仅启用项）
     * @apiNote GET /api/system/dict/data/options/{dictCode}（需登录）
     */
    @SaCheckLogin   // 只校验登录，不校验权限点——下拉是全员公用的基础设施
    @GetMapping("/options/{dictCode}")
    public Result<List<SysDictDataVO>> options(@PathVariable String dictCode, HttpServletRequest request) {
        log.info("用户[{}] 请求[下拉字典 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dictCode, IPUtils.getClientIp(request));
        List<SysDictData> list = sysDictDataService.findByDictCode(dictCode);            // XML 已过滤 status=0 且 sort ASC
        return Result.success(list.stream().map(SysDictDataVO::from).toList());
    }
}
