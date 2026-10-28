package com.kk.stumanager.modules.student.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduCollegeQuery;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import com.kk.stumanager.modules.student.vo.EduCollegeVO;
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
import cn.dev33.satoken.annotation.SaCheckRole;
import org.springframework.web.bind.annotation.RequestParam;

/** 学院管理 */
@Slf4j
@RestController
@RequestMapping("/edu/college")
public class EduCollegeController {

    private final EduCollegeService eduCollegeService;

    public EduCollegeController(EduCollegeService eduCollegeService) {
        this.eduCollegeService = eduCollegeService;
    }

    // 权限：仅需登录。**不要用 system:college:list 替代**——那是"系统管理"菜单权限， 业务角色（辅导员/书记/院长/学生）没有它，若业务页调分页接口会在控制台弹"无权限"。
    /**
     * 查询学院下拉选项
     *
     * 登录即可，供业务页面筛选/表单使用。
     *
     * 无请求参数（无路径参数、无 query 参数、无请求体）；最多返回 100 条。
     *
     * @return 统一返回体，data 为学院列表（最多 100 条，元素为 `EduCollegeVO`）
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

    // 权限：需登录且拥有 system:college:list 权限。
    /**
     * 分页查询学院
     *
     * @param query 分页查询条件（所有字段可空）：keyword 学院编码/名称模糊匹配；pageNum 页码（默认 1）；
     *              pageSize 每页条数（默认 10）；deleted 删除状态（0正常 1已删除；当前接口仅返回未删除数据）
     * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 `EduCollegeVO` 列表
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

    // 权限：需登录且拥有 system:college:list 权限。
    /**
     * 按 ID 查询学院
     *
     * @param id 学院 ID（路径参数，必须为正整数）
     * @return 统一返回体，data 为 `EduCollegeVO`；不存在时 code=404
     */
    @SaCheckPermission("system:college:list")
    @GetMapping("/{id}")
    public Result<EduCollegeVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询学院详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // Service 的 findById 自带 404 兜底，这里转 VO 后包装返回
        return Result.success(EduCollegeVO.from(eduCollegeService.findById(id)));
    }

    // 权限：需登录且拥有 system:college:add 权限。
    /**
     * 新增学院
     *
     * @param dto 学院入参（JSON，字段详见 `EduCollegeCreate`）：collegeCode 编码（必填，2~20 位，
     *            未删除记录内唯一，软删后可复用）；collegeName 名称（必填，≤50 字）；sort 排序（可空，默认 0）；status 状态（0正常 1停用，默认 0）
     * @return 统一返回体，data 为新学院 ID；编码已存在时 code=400
     */
    @SaCheckPermission("system:college:add")
    @OperationLog(module = "学院管理", action = "新增学院")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid EduCollegeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增学院 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getCollegeCode(), IPUtils.getClientIp(request));
        // @Valid 触发 DTO 校验注解，失败由全局异常处理器转 400
        return Result.success(eduCollegeService.create(dto));
    }

    // 权限：需登录且拥有 system:college:update 权限。学院编码不可修改。
    /**
     * 修改学院
     *
     * @param id  学院 ID（路径参数，必须为正整数）
     * @param dto 学院入参（JSON，字段同新增）：collegeCode 编码仅作占位、不生效；
     *            collegeName 名称（必填）、sort 排序（可空）、status 状态（可空）按需覆盖
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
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

    // 权限：需登录且拥有 system:college:delete 权限。学院下存在专业时 code=400。
    /**
     * 逻辑删除学院
     *
     * 逻辑删除：仅标记删除状态，记录仍保留。
     *
     * @param id 学院 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:college:delete")
    @OperationLog(module = "学院管理", action = "删除学院")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除学院 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduCollegeService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 system:college:delete 权限。操作不可恢复，前端需弹窗二次确认；学院下存在专业时 code=400。
    /**
     * 彻底删除学院
     *
     * 物理删除，无需先逻辑删除。
     *
     * @param id 学院 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:college:delete")
    @OperationLog(module = "学院管理", action = "彻底删除学院")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除学院 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduCollegeService.deleteHard(id);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 学院管理回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<EduCollege>> recycleEduCollegePage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[学院管理回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(eduCollegeService.recycleEduCollegePage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 学院管理回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404；编码已被未删除记录占用时 code=400，msg 含占用者名称及 ID
     */
    @SaCheckRole("admin")
    @OperationLog(module = "学院管理", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreEduCollege(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[学院管理回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduCollegeService.restoreEduCollege(id);
        return Result.success();
    }

}