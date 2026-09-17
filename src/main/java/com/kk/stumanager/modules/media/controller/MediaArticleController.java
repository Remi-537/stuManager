package com.kk.stumanager.modules.media.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.media.dto.MediaArticleCreate;
import com.kk.stumanager.modules.media.dto.MediaArticleQuery;
import com.kk.stumanager.modules.media.dto.MediaArticleUpdate;
import com.kk.stumanager.modules.media.service.MediaArticleService;
import com.kk.stumanager.modules.media.vo.MediaArticleVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.media.entity.MediaArticle;
import org.springframework.web.bind.annotation.RequestParam;

/** 学院宣传统计 */
// 对外发布的文章/视频登记、阅读点赞等计数，按平台与级别统计。
@Slf4j
@Validated
@RestController
@RequestMapping("/media/article")
@RequiredArgsConstructor
public class MediaArticleController {

    private final MediaArticleService mediaArticleService;

    // 权限：需登录且拥有 media:article:list 权限（admin 全量；书记/院长/辅导员=本院）。
    /**
     * 分页查作品
     *
     * @param query 查询条件：platformId 平台（可空）、level 级别（可空）、keyword 标题/作者模糊（可空）、
     *              startDate/endDate 发布日范围（可空 YYYY-MM-DD）、pageNum/pageSize 分页（可空默认 1/10，上限 100）
     * @return 统一返回体，data 为分页结果（发布日倒序，含平台名/学院名/登记人姓名）
     */
    @SaCheckPermission("media:article:list")
    @OperationLog(module = "媒体宣传", action = "分页查作品")
    @GetMapping("/page")
    public Result<PageResult<MediaArticleVO>> page(@ModelAttribute MediaArticleQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[作品分页], IP地址为 {}", StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(mediaArticleService.page(query));
    }

    // 权限：需登录且拥有 media:article:list 权限；跨院访问=404 防探测。
    /**
     * 查作品详情
     *
     * @param id 作品 ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为作品详情；不存在/越权 code=404
     */
    @SaCheckPermission("media:article:list")
    @OperationLog(module = "媒体宣传", action = "查作品详情")
    @GetMapping("/{id}")
    public Result<MediaArticleVO> detail(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[作品详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsLong(), id, IPUtils.getClientIp(request));
        return Result.success(mediaArticleService.detail(id));
    }

    // 权限：需登录且拥有 media:article:add 权限（书记/院长/辅导员/admin；学院自动取登记人学院）。
    /**
     * 登记作品
     *
     * @param dto 入参：platformId 平台（必填须启用）、title 标题（必填 ≤200）、level 级别（可空 ≤20）、
     *            publishTime 发布日（必填 YYYY-MM-DD）、url/author/content/coverImage/remark（可空）、
     *            readCount/likeCount/watchCount/commentCount（可空默认 0，≥0）、score 考核分值（可空默认 0，≤999.99）
     * @return 统一返回体，data 为新作品 ID；平台停用 code=400
     */
    @SaCheckPermission("media:article:add")
    @OperationLog(module = "媒体宣传", action = "登记作品")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid MediaArticleCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[登记作品], IP地址为 {}", StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(mediaArticleService.create(dto));
    }

    // 权限：需登录且拥有 media:article:edit 权限（本院范围；字段 null=不修改）。
    /**
     * 编辑作品
     *
     * @param id  作品 ID（路径参数，必填，≥1）
     * @param dto 入参（字段同登记，全部可空=不修改；platformId 换了会重校验并刷新平台名快照）
     * @return 统一返回体（data 恒为 null）；不存在/越权 code=404
     */
    @SaCheckPermission("media:article:edit")
    @OperationLog(module = "媒体宣传", action = "编辑作品")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid MediaArticleUpdate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑作品 id={}], IP地址为 {}", StpUtil.getLoginIdAsLong(), id, IPUtils.getClientIp(request));
        mediaArticleService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 media:article:delete 权限（本院范围，软删）。
    /**
     * 删除作品
     *
     * @param id 作品 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；不存在/越权 code=404
     */
    @SaCheckPermission("media:article:delete")
    @OperationLog(module = "媒体宣传", action = "删除作品")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除作品 id={}], IP地址为 {}", StpUtil.getLoginIdAsLong(), id, IPUtils.getClientIp(request));
        mediaArticleService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 media:article:list 权限（统计范围同分页口径）。
    /**
     * 查统计汇总
     *
     * @return 统一返回体，data = {byPlatform:[{platformId,platformName,articleCount,readTotal,likeTotal,scoreTotal}],
     *         byLevel:[{level,articleCount,readTotal,scoreTotal}]}
     */
    @SaCheckPermission("media:article:list")
    @OperationLog(module = "媒体宣传", action = "查统计汇总")
    @GetMapping("/statistics")
    public Result<Map<String, Object>> statistics(HttpServletRequest request) {
        log.info("用户[{}] 请求[宣传统计], IP地址为 {}", StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(mediaArticleService.statistics());
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 学院宣传统计回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<MediaArticle>> recycleMediaArticlePage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[学院宣传统计回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(mediaArticleService.recycleMediaArticlePage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 学院宣传统计回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "学院宣传统计", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreMediaArticle(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[学院宣传统计回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        mediaArticleService.restoreMediaArticle(id);
        return Result.success();
    }

}