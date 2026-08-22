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

import java.util.List;

/**
 * 字典类型接口：分页查询、详情、新增、修改、删除（需对应权限）。
 */
@Slf4j
@RestController
@RequestMapping("/api/system/dict/type")
public class SysDictTypeController {

    private final SysDictTypeService sysDictTypeService;

    public SysDictTypeController(SysDictTypeService sysDictTypeService) {
        this.sysDictTypeService = sysDictTypeService;
    }

    /**
     * 分页查询字典类型
     *
     * @param query 查询条件：keyword + 分页参数
     * @return 统一返回体，data 为分页结果（total + records）
     * @apiNote GET /api/system/dict/type/page（需拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/page")
    public Result<PageResult<SysDictTypeVO>> page(SysDictTypeQuery query, HttpServletRequest request) {
        // 日志三元组：谁 + 做了什么 + 从哪来
        log.info("用户[{}] 请求[分页查询字典类型 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        PageResult<SysDictType> page = sysDictTypeService.page(query);                 // ① 业务分页查询
        List<SysDictTypeVO> records = page.getRecords().stream()                       // ② 实体 → VO
                .map(SysDictTypeVO::from).toList();                                     //    （出网必经 VO）
        return Result.success(new PageResult<>(page.getTotal(), records));              // ③ 统一返回体
    }

    /**
     * 按 ID 查询字典类型
     *
     * @param id 类型 ID
     * @return 统一返回体，data 为类型信息；不存在时 code=404
     * @apiNote GET /api/system/dict/type/{id}（需拥有 system:dict:list 权限）
     */
    @SaCheckPermission("system:dict:list")
    @GetMapping("/{id}")
    public Result<SysDictTypeVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询字典类型详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(SysDictTypeVO.from(sysDictTypeService.findById(id)));    // 不存在时 Service 抛 404
    }

    /**
     * 新增字典类型
     *
     * @param dto 类型入参（编码 + 名称）
     * @return 统一返回体，data 为新类型 ID
     * @apiNote POST /api/system/dict/type（需拥有 system:dict:add 权限）
     */
    @SaCheckPermission("system:dict:add")
    @OperationLog(module = "字典管理", action = "新增字典类型")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid SysDictTypeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增字典类型 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getDictCode(), IPUtils.getClientIp(request));
        return Result.success(sysDictTypeService.create(dto));                         // 查重/默认值都在 Service
    }

    /**
     * 修改字典类型
     *
     * @param id  类型 ID
     * @param dto 类型入参（编码不可修改）
     * @return 统一返回体
     * @apiNote PUT /api/system/dict/type/{id}（需拥有 system:dict:update 权限）
     */
    @SaCheckPermission("system:dict:update")
    @OperationLog(module = "字典管理", action = "修改字典类型")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid SysDictTypeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改字典类型 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictTypeService.update(id, dto);                                            // 编码不可改（Service 内契约）
        return Result.success();
    }

    /**
     * 删除字典类型
     *
     * @param id 类型 ID
     * @return 统一返回体
     * @apiNote DELETE /api/system/dict/type/{id}（需拥有 system:dict:delete 权限）
     */
    @SaCheckPermission("system:dict:delete")
    @OperationLog(module = "字典管理", action = "删除字典类型")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除字典类型 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysDictTypeService.delete(id);                                                 // 有数据的类型会被 Service 拒绝
        return Result.success();
    }
}
