package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.dto.SysDictTypeCreate;
import com.kk.stumanager.module.system.dto.SysDictTypeQuery;
import com.kk.stumanager.module.system.entity.SysDictType;
import com.kk.stumanager.module.system.service.SysDictTypeService;
import com.kk.stumanager.module.system.vo.SysDictTypeVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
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
 * 系统维护/字典管理/字典类型
 *
 * @module 学工管理系统
 *
 * 字典类型分页查询、详情、新增、修改、删除（删除前检查关联数据）。
 */
@Slf4j
@RestController
@RequestMapping("/system/dict/type")
public class SysDictTypeController {

    private final SysDictTypeService sysDictTypeService;

    public SysDictTypeController(SysDictTypeService sysDictTypeService) {
        this.sysDictTypeService = sysDictTypeService;
    }

    /**
     * 分页查询字典类型
     *
     * 权限要求：需登录且拥有 system:dict:list 权限。
     *
     * @param query 查询条件：keyword（可空，类型编码/名称模糊匹配）、pageNum（可空，默认 1）、
     *              pageSize（可空，默认 10，上限 100）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 {@code SysDictTypeVO} 列表
     *         （id/dictCode/dictName/status/remark/createTime；按 id 升序）
     * @apiNote GET /system/dict/type/page（需登录且拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/page")
    public Result<PageResult<SysDictTypeVO>> page(@ModelAttribute SysDictTypeQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询字典类型 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysDictType> page = sysDictTypeService.page(query);
        List<SysDictTypeVO> records = page.getRecords().stream().map(SysDictTypeVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询字典类型
     *
     * 权限要求：需登录且拥有 system:dict:list 权限。
     *
     * @param id 类型 ID（路径参数，正整数）
     * @return 统一返回体，data 为 {@code SysDictTypeVO}（id/dictCode/dictName/status/remark/createTime）；不存在时 code=404
     * @apiNote GET /system/dict/type/{id}（需登录且拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/{id}")
    public Result<SysDictTypeVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询字典类型详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysDictTypeVO.from(sysDictTypeService.findById(id)));
    }

    /**
     * 新增字典类型
     *
     * 权限要求：需登录且拥有 system:dict:add 权限。
     *
     * @param dto 类型入参 {@code SysDictTypeCreate}：dictCode 编码（必填，2~50 位，全局唯一）、
     *            dictName 名称（必填）、status 状态（可空，默认 0；0 正常/1 停用）、remark 备注（可空）
     * @return 统一返回体，data 为新类型 ID；编码已存在时 code=400
     * @apiNote POST /system/dict/type（需登录且拥有 system:dict:add 权限）
     */
    @SaCheckPermission("system:dict:add")
    @OperationLog(module = "字典管理", action = "新增字典类型")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysDictTypeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增字典类型 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getDictCode(), IPUtils.getClientIp(request));
        return Result.success(sysDictTypeService.create(dto));
    }

    /**
     * 修改字典类型
     *
     * 权限要求：需登录且拥有 system:dict:update 权限。类型编码不可修改。
     *
     * @param id  类型 ID（路径参数，正整数）
     * @param dto 类型入参 {@code SysDictTypeCreate}：dictName/status/remark 生效；dictCode 仍需按 2~50 位校验传入，但不参与更新
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /system/dict/type/{id}（需登录且拥有 system:dict:update 权限）
     */
    @SaCheckPermission("system:dict:update")
    @OperationLog(module = "字典管理", action = "修改字典类型")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid SysDictTypeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改字典类型 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictTypeService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除字典类型
     *
     * 权限要求：需登录且拥有 system:dict:delete 权限。该类型下存在字典数据时禁止删除（code=400）。
     *
     * @param id 类型 ID（路径参数，正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /system/dict/type/{id}（需登录且拥有 system:dict:delete 权限）
     */
    @SaCheckPermission("system:dict:delete")
    @OperationLog(module = "字典管理", action = "删除字典类型")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除字典类型 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictTypeService.delete(id);
        return Result.success();
    }
}