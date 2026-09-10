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
import org.springframework.web.bind.annotation.ModelAttribute;   // GET 查询对象标注：文档工具按字段展开为 query 参数（Boot4 已移除 @ParameterObject）

import java.util.List;

/**
 * 系统维护/字典管理/字典数据
 *
 * @module 学工管理系统
 *
 * 字典数据分页查询、详情、新增、修改、删除；下拉接口（全员可用）。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/system/dict/data")
public class SysDictDataController {

    private final SysDictDataService sysDictDataService;

    public SysDictDataController(SysDictDataService sysDictDataService) {
        this.sysDictDataService = sysDictDataService;
    }

    /**
     * 分页查询字典数据
     *
     * 权限要求：需登录且拥有 system:dict:list 权限。
     *
     * @param query 查询条件：dictCode（可空，所属类型编码精确匹配，如 gender）、
     *              keyword（可空，标签/值模糊匹配）、pageNum（可空，默认 1）、pageSize（可空，默认 10，上限 100）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 {@code SysDictDataVO} 列表
     *         （id/dictCode/dictLabel/dictValue/sort/status/remark/createTime；按 dictCode 升序、sort 升序）
     * @apiNote GET /system/dict/data/page?dictCode=gender（需登录且拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/page")
    public Result<PageResult<SysDictDataVO>> page(@ModelAttribute SysDictDataQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询字典数据 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysDictData> page = sysDictDataService.page(query);
        List<SysDictDataVO> records = page.getRecords().stream().map(SysDictDataVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询字典数据
     *
     * 权限要求：需登录且拥有 system:dict:list 权限。
     *
     * @param id 数据 ID（路径参数，最小 1）
     * @return 统一返回体，data 为 {@code SysDictDataVO}（id/dictCode/dictLabel/dictValue/sort/status/remark/createTime）；不存在时 code=404
     * @apiNote GET /system/dict/data/{id}（需登录且拥有 system:dict:list 权限）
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
     * 权限要求：需登录且拥有 system:dict:add 权限。
     *
     * @param dto 数据入参 {@code SysDictDataCreate}：dictCode 所属类型编码（必填）、dictLabel 展示标签（必填）、
     *            dictValue 存储值（必填，同类型下唯一）、sort 排序（可空，默认 0）、
     *            status 状态（可空，默认 0；0 正常/1 停用）、remark 备注（可空）
     * @return 统一返回体，data 为新数据 ID；同编码下值重复时 code=400
     * @apiNote POST /system/dict/data（需登录且拥有 system:dict:add 权限）
     */
    @SaCheckPermission("system:dict:add")
    @OperationLog(module = "字典管理", action = "新增字典数据")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysDictDataCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增字典数据 {}//{}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getDictCode(), dto.getDictValue(), IPUtils.getClientIp(request));
        return Result.success(sysDictDataService.create(dto));
    }

    /**
     * 修改字典数据
     *
     * 权限要求：需登录且拥有 system:dict:update 权限。dictCode/dictValue 为业务引用键，不可修改。
     *
     * @param id  数据 ID（路径参数，最小 1）
     * @param dto 数据入参 {@code SysDictDataCreate}：dictLabel/sort/status/remark 生效；
     *            dictCode/dictValue 仍需按非空校验传入，但不参与更新
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /system/dict/data/{id}（需登录且拥有 system:dict:update 权限）
     */
    @SaCheckPermission("system:dict:update")
    @OperationLog(module = "字典管理", action = "修改字典数据")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id, @RequestBody @Valid SysDictDataCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改字典数据 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictDataService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除字典数据
     *
     * 权限要求：需登录且拥有 system:dict:delete 权限。
     *
     * @param id 数据 ID（路径参数，最小 1）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /system/dict/data/{id}（需登录且拥有 system:dict:delete 权限）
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
     * 查询字典下拉选项（按类型编码）
     *
     * 权限要求：仅需登录（全员可用，无权限点限制）。所有模块表单下拉框的数据源。
     *
     * @param dictCode 字典类型编码（路径参数，必填，如 gender / leave_type）
     * @return 统一返回体，data 为 {@code SysDictDataVO} 列表（仅 status=0 的启用项，按 sort 升序；
     *         元素含 id/dictCode/dictLabel/dictValue/sort/status/remark/createTime）
     * @apiNote GET /system/dict/data/options/{dictCode}（需登录）
     */
    @SaCheckLogin
    @GetMapping("/options/{dictCode}")
    public Result<List<SysDictDataVO>> options(@PathVariable String dictCode, HttpServletRequest request) {
        log.info("用户[{}] 请求[下拉字典 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dictCode, IPUtils.getClientIp(request));
        List<SysDictData> list = sysDictDataService.findByDictCode(dictCode);
        return Result.success(list.stream().map(SysDictDataVO::from).toList());
    }
}