package com.kk.stumanager.modules.media.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.media.dto.MediaInfoCreate;
import com.kk.stumanager.modules.media.dto.MediaInfoQuery;
import com.kk.stumanager.modules.media.dto.MediaInfoUpdate;
import com.kk.stumanager.modules.media.service.MediaService;
import com.kk.stumanager.modules.media.vo.MediaInfoVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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

/** 媒体信息 */
@Slf4j
@Validated
@RestController
@RequestMapping("/media")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    // 权限：需登录且拥有 media:info:list 权限（辅导员本班、书记/院长本院）。
    /**
     * 分页查询媒体信息
     *
     * 数据范围：院长/书记本院、辅导员本班。
     *
     * @param query 查询条件（URL 查询串，全部可空）：platform 平台、status 状态、
     *              keyword 学生姓名/学号模糊、filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码、pageSize 每页条数（默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 MediaInfoVO
     */
    @SaCheckPermission("media:info:list")
    @GetMapping("/page")
    public Result<PageResult<MediaInfoVO>> page(@ModelAttribute MediaInfoQuery query,
                                                HttpServletRequest request) {
        log.info("用户[{}] 请求[媒体信息分页], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(mediaService.page(query));
    }

    // 权限：需登录且拥有 media:info:my 权限（学生本人）。
    /**
     * 分页查询我的媒体信息
     *
     * 仅返回登录学生本人的媒体信息记录。
     *
     * @param query 查询条件（URL 查询串，全部可空）：platform 平台、status 状态、
     *              pageNum 页码、pageSize 每页条数
     * @return 统一返回体，data 为 {total, records}
     */
    @SaCheckPermission("media:info:my")
    @GetMapping("/my/page")
    public Result<PageResult<MediaInfoVO>> myPage(@ModelAttribute MediaInfoQuery query,
                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[我的媒体信息分页], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(mediaService.myPage(query));
    }

    // 权限：需登录且拥有 media:info:list 权限（教师范围内可查）。
    /**
     * 查询媒体信息详情
     *
     * @param id 记录ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为 MediaInfoVO；不存在 code=404；越权 code=403
     */
    @SaCheckPermission("media:info:list")
    @GetMapping("/{id}")
    public Result<MediaInfoVO> detail(@PathVariable @Min(1) Long id,
                                      HttpServletRequest request) {
        log.info("用户[{}] 请求[媒体信息详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                id, IPUtils.getClientIp(request));
        return Result.success(mediaService.detail(id));
    }

    // 权限：需登录且拥有 media:info:add 权限（教师为学生登记）。
    /**
     * 登记媒体信息
     *
     * 教师为学生登记社交媒体账号信息。
     *
     * @param dto 登记入参（JSON 请求体）：studentId 学生ID、platform 平台、accountName 账号名称、
     *            accountUrl 链接、contentType 内容类型、followerCount 粉丝数、status 状态、remark 备注
     * @return 统一返回体，data 为新记录 ID；学生不存在 code=400；越权 code=403
     */
    @SaCheckPermission("media:info:add")
    @OperationLog(module = "媒体信息", action = "登记")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid MediaInfoCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[登记媒体信息 studentId={} platform={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getStudentId(), dto.getPlatform(),
                IPUtils.getClientIp(request));
        return Result.success(mediaService.create(dto));
    }

    // 权限：需登录且拥有 media:info:edit 权限（教师编辑）。
    /**
     * 编辑媒体信息
     *
     * 关联学生不可改；其余字段均可覆盖。
     *
     * @param id  记录ID（路径参数，必填，≥1）
     * @param dto 编辑入参（JSON 请求体）：platform/accountName/accountUrl/contentType/followerCount/status/remark
     * @return 统一返回体（data 恒为 null）；不存在 code=404；越权 code=403
     */
    @SaCheckPermission("media:info:edit")
    @OperationLog(module = "媒体信息", action = "编辑")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid MediaInfoUpdate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑媒体信息 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                id, IPUtils.getClientIp(request));
        mediaService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 media:info:delete 权限（书记/院长/admin）。
    /**
     * 删除媒体信息
     *
     * 软删除；仅书记/院长/admin 可操作。
     *
     * @param id 记录ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；不存在 code=404；越权 code=403
     */
    @SaCheckPermission("media:info:delete")
    @OperationLog(module = "媒体信息", action = "删除")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[删除媒体信息 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                id, IPUtils.getClientIp(request));
        mediaService.delete(id);
        return Result.success();
    }
}