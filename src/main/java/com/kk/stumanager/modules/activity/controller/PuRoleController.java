package com.kk.stumanager.modules.activity.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.activity.dto.PuRoleAssign;
import com.kk.stumanager.modules.activity.dto.PuRoleCreate;
import com.kk.stumanager.modules.activity.service.PuRoleService;
import com.kk.stumanager.modules.activity.vo.ActivityPuRoleVO;
import com.kk.stumanager.modules.activity.vo.PuRoleVO;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 活动PU档位 */
// 权限分两层，别混：
//   · 全局档位维护（增删改）是**系统级配置**，只给 admin（菜单「活动PU档位」→ activity:pu:role）；
//   · 活动"开放哪几档、各自多少分"是**业务动作**，走 activity:manage + 数据范围闸，
//     所以它挂在 /pu-role/activity/{id} 上（见本类下半部分），club_leader 办自己的活动时能配。
@Slf4j
@Validated
@RestController
@RequestMapping("/pu-role")
public class PuRoleController {

    private final PuRoleService puRoleService;

    public PuRoleController(PuRoleService puRoleService) {
        this.puRoleService = puRoleService;
    }

    // 权限：仅 admin（活动PU档位菜单）——档位是系统级字典，不是业务数据。
    /**
     * 档位列表（管理端维护页）
     *
     * @param keyword 角色名称/编码模糊匹配（可空）
     * @param status  状态过滤：0启用 1停用（可空 = 全部）
     * @return 统一返回体，data 为 `PuRoleVO` 列表（含状态文案），按 sort 升序
     */
    @SaCheckPermission("activity:pu:role")
    @GetMapping("/list")
    public Result<List<PuRoleVO>> list(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Integer status,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[PU 档位列表 keyword={} status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), keyword, status, IPUtils.getClientIp(request));
        return Result.success(puRoleService.list(keyword, status));
    }

    // 权限：仅需登录——学生报名时要看到可选身份及其分值，这是报名流程的一部分，不是管理动作。
    /**
     * 启用中的档位（报名选角色下拉）
     *
     * @return 只含 status=0 的档位，按 sort 升序；学生端据此渲染"以什么身份参加"
     */
    @SaCheckLogin
    @GetMapping("/enabled")
    public Result<List<PuRoleVO>> enabled(HttpServletRequest request) {
        log.info("用户[{}] 请求[可选 PU 档位], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(puRoleService.listEnabled());
    }

    // 权限：仅 admin（活动PU档位菜单）。
    /**
     * 新增档位
     *
     * @param dto 入参：roleCode 编码（小写字母开头，唯一）、roleName 名称、defaultPu 默认分值（0~20，0.5 步进）、
     *            sort 排序、status 0启用/1停用、remark 备注
     * @return 新档位 ID；编码重复或分值不合规 code=400
     */
    @SaCheckPermission("activity:pu:role")
    @OperationLog(module = "活动PU档位", action = "新增档位")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid PuRoleCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增 PU 档位 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getRoleCode(), IPUtils.getClientIp(request));
        return Result.success(puRoleService.create(dto));
    }

    // 权限：仅 admin（活动PU档位菜单）。
    /**
     * 编辑档位
     *
     * @param id  档位 ID
     * @param dto 入参同新增；**roleCode 不可修改**（传了不同值会 400）
     * @return 统一返回体（data 恒为 null）
     */
    @SaCheckPermission("activity:pu:role")
    @OperationLog(module = "活动PU档位", action = "编辑档位")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid PuRoleCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑 PU 档位 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        puRoleService.update(id, dto);
        return Result.success();
    }

    // 权限：仅 admin（活动PU档位菜单）。
    /**
     * 删除档位
     *
     * 已被报名选过的档位不允许删除（历史报名的角色名会变空），请改为「停用」。
     *
     * @param id 档位 ID
     * @return 统一返回体；不存在 code=404；已被报名引用 code=400
     */
    @SaCheckPermission("activity:pu:role")
    @OperationLog(module = "活动PU档位", action = "删除档位")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除 PU 档位 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        puRoleService.delete(id);
        return Result.success();
    }

    // 权限：仅需登录——报名弹窗要展示"以该身份报名可得多少分"。
    /**
     * 某活动开放的档位（含活动覆盖后的生效分值）
     *
     * @param id 活动 ID
     * @return `ActivityPuRoleVO` 列表；活动不存在或跨院 code=404
     */
    @SaCheckLogin
    @GetMapping("/activity/{id}")
    public Result<List<ActivityPuRoleVO>> activityRoles(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[活动开放档位 activityId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(puRoleService.activityRoles(id));
    }

    // 权限：需登录且拥有 activity:manage；数据范围由 Service 复核（教师限本院、club_leader 限本组织）。
    /**
     * 覆盖式配置某活动开放的档位
     *
     * 入参为 `{roles:[{puRoleId, puScore}]}`，puScore 可空 = 取档位默认值；
     * 只允许在草稿/报名中阶段修改（活动开始后再改等于事后改规则）。
     *
     * @param id  活动 ID
     * @param dto 档位配置（覆盖式：不在列表里的档位视为本活动不开放）
     * @return 统一返回体；越权（含跨院/非本组织）code=404，状态不允许或档位非法 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "配置PU档位")
    @PutMapping("/activity/{id}")
    public Result<Void> assignActivityRoles(@PathVariable @Min(1) Long id,
                                            @RequestBody PuRoleAssign dto,
                                            HttpServletRequest request) {
        log.info("用户[{}] 请求[配置活动 PU 档位 activityId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        puRoleService.assignActivityRoles(id, dto);
        return Result.success();
    }
}
