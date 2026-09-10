package com.kk.stumanager.module.student.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.student.dto.EduCollegeCreate;
import com.kk.stumanager.module.student.dto.EduCollegeQuery;
import com.kk.stumanager.module.student.entity.EduCollege;
import com.kk.stumanager.module.student.service.EduCollegeService;
import com.kk.stumanager.module.student.vo.EduCollegeVO;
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
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/**
 * 系统维护/学院管理
 *
 * @module 学工管理系统
 *
 * <p>学院分页查询、详情、新增、修改、删除（逻辑删除）、彻底删除。</p>
 *
 * <p>另含「下拉选项」接口（仅需登录，供业务页面筛选/表单使用，最多返回 100 条）。</p>
 */
@Slf4j
@RestController
@RequestMapping("/edu/college")
public class EduCollegeController {

    private final EduCollegeService eduCollegeService;

    public EduCollegeController(EduCollegeService eduCollegeService) {
        this.eduCollegeService = eduCollegeService;
    }

    /**
     * 学院下拉选项（登录即可，供业务页面筛选/表单使用）
     *
     * 权限要求：仅需登录。**不要用 system:college:list 替代**——那是"系统管理"菜单权限，
     * 业务角色（辅导员/书记/院长/学生）没有它，若业务页调分页接口会在控制台弹"无权限"。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体；分页固定取前 500 条，但 Service 分页上限收敛为 100）。
     *
     * @return 统一返回体，data 为学院列表（最多 100 条——传 500 被 Service 分页上限收敛，元素为 {@code EduCollegeVO}）
     * @apiNote GET /edu/college/options（需登录）
     */
    @SaCheckLogin
    @GetMapping("/options")
    public Result<List<EduCollegeVO>> options(HttpServletRequest request) {
        log.info("用户[{}] 请求[学院下拉选项], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        EduCollegeQuery query = new EduCollegeQuery();
        query.setPageNum(1);
        query.setPageSize(500);
        PageResult<EduCollege> page = eduCollegeService.page(query);
        return Result.success(page.getRecords().stream().map(EduCollegeVO::from).toList());
    }

    /**
     * 分页查询学院
     *
     * 权限要求：需登录且拥有 system:college:list 权限。
     *
     * @param query 分页查询条件（所有字段可空）：keyword 学院编码/名称模糊匹配；pageNum 页码（默认 1）；
     *              pageSize 每页条数（默认 10）；deleted 删除状态（0正常 1已删除）——
     *              注意：Service 对 page/export 无条件 setDeleted(0)，学院的回收站视图与恢复入口当前未实现，
     *              因此传 deleted=1 查不到已软删学院（软删数据只能靠硬删接口处理）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 {@code EduCollegeVO} 列表
     * @apiNote GET /edu/college/page?keyword=计算机（需登录且拥有 system:college:list 权限）
     */
    @SaCheckPermission("system:college:list")
    @GetMapping("/page")
    public Result<PageResult<EduCollegeVO>> page(@ModelAttribute EduCollegeQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询学院 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // Service 返回实体分页，这里用 Stream 逐个转 VO（学院无联表字段，实体→VO 即可）
        PageResult<EduCollege> page = eduCollegeService.page(query);
        List<EduCollegeVO> records = page.getRecords().stream().map(EduCollegeVO::from).toList();
        return Result.success(new PageResult<>(page.getTotal(), records));
    }

    /**
     * 按 ID 查询学院
     *
     * 权限要求：需登录且拥有 system:college:list 权限。
     *
     * @param id 学院 ID（路径参数，必须为正整数）
     * @return 统一返回体，data 为 {@code EduCollegeVO}；不存在时 code=404
     * @apiNote GET /edu/college/{id}（需登录且拥有 system:college:list 权限）
     */
    @SaCheckPermission("system:college:list")
    @GetMapping("/{id}")
    public Result<EduCollegeVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询学院详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // Service 的 findById 自带 404 兜底，这里转 VO 后包装返回
        return Result.success(EduCollegeVO.from(eduCollegeService.findById(id)));
    }

    /**
     * 新增学院
     *
     * 权限要求：需登录且拥有 system:college:add 权限。
     *
     * @param dto 学院入参（JSON，字段详见 {@code EduCollegeCreate}）：collegeCode 编码（必填，2~20 位，
     *            全局唯一）；collegeName 名称（必填，≤50 字）；sort 排序（可空，默认 0）；status 状态（0正常 1停用，默认 0）
     * @return 统一返回体，data 为新学院 ID；编码已存在时 code=400
     * @apiNote POST /edu/college（需登录且拥有 system:college:add 权限）
     */
    @SaCheckPermission("system:college:add")
    @OperationLog(module = "学院管理", action = "新增学院")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid EduCollegeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增学院 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getCollegeCode(), IPUtils.getClientIp(request));
        // @Valid 触发 DTO 校验注解，失败由全局异常处理器转 400
        return Result.success(eduCollegeService.create(dto));
    }

    /**
     * 修改学院
     *
     * 权限要求：需登录且拥有 system:college:update 权限。学院编码不可修改。
     *
     * @param id  学院 ID（路径参数，必须为正整数）
     * @param dto 学院入参（JSON，字段同新增）：collegeCode 编码仅作占位、不生效；
     *            collegeName 名称（必填）、sort 排序（可空）、status 状态（可空）按需覆盖
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /edu/college/{id}（需登录且拥有 system:college:update 权限）
     */
    @SaCheckPermission("system:college:update")
    @OperationLog(module = "学院管理", action = "修改学院")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid EduCollegeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改学院 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // 修改类接口不返回数据，用 Result<Void> 表示「无业务数据」
        eduCollegeService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除学院（逻辑删除）
     *
     * 权限要求：需登录且拥有 system:college:delete 权限。手写 SQL 软删（deleted=1）；学院下存在专业时 code=400。
     *
     * @param id 学院 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /edu/college/{id}（需登录且拥有 system:college:delete 权限）
     */
    @SaCheckPermission("system:college:delete")
    @OperationLog(module = "学院管理", action = "删除学院")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除学院 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduCollegeService.delete(id);
        return Result.success();
    }

    /**
     * 彻底删除学院（物理删除，无需先软删除）
     *
     * 权限要求：需登录且拥有 system:college:delete 权限。操作不可恢复，前端需弹窗二次确认；学院下存在专业时 code=400。
     *
     * @param id 学院 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /edu/college/{id}/hard（需登录且拥有 system:college:delete 权限）
     */
    @SaCheckPermission("system:college:delete")
    @OperationLog(module = "学院管理", action = "彻底删除学院")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除学院 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduCollegeService.deleteHard(id);
        return Result.success();
    }
}
