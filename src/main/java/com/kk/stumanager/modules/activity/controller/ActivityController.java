package com.kk.stumanager.modules.activity.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.activity.dto.ActivityCreate;
import com.kk.stumanager.modules.activity.dto.ActivityQuery;
import com.kk.stumanager.modules.activity.dto.SignupQuery;
import com.kk.stumanager.modules.activity.dto.SignupCreate;
import com.kk.stumanager.modules.activity.service.ActivityService;
import com.kk.stumanager.modules.activity.vo.ActivityVO;
import com.kk.stumanager.modules.activity.vo.SignupVO;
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
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import org.springframework.web.bind.annotation.RequestParam;

/** 活动管理 */
@Slf4j
@Validated
@RestController
@RequestMapping("/activity")
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    // ===== 活动管理（学生管理员 / 管理员）=====

    // 权限：需登录且拥有 activity:manage 权限（学生管理员/管理员）。
    /**
     * 创建活动
     *
     * 创建后为草稿状态，学生看不到；发布后才进入可报名列表。主办学院按发布者归属（第 43 课院级收口）。
     *
     * @param dto 活动入参（JSON 请求体，必填）：title 标题（必填，≤100 字）；category 类别（必填，1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它）；
     *            startTime 开始时间、endTime 结束时间、signupDeadline 报名截止（三者必填，须满足 报名截止 ≤ 开始 < 结束）；
     *            capacity 名额（可空，默认 0=不限）；content/location/remark（可空）；
     *            collegeId 主办学院（仅 admin 创建必填；其他角色服务端强制填本院，传了也忽略）
     * @return 统一返回体，data 为新活动 ID；非学生管理员 code=403；时间不合法或 admin 未选主办学院 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "创建活动")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid ActivityCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[创建活动 title={}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getTitle(), IPUtils.getClientIp(request));
        return Result.success(activityService.create(dto));
    }

    // 权限：需登录且拥有 activity:manage 权限（学生管理员/管理员）。
    /**
     * 编辑活动
     *
     * 只有草稿或报名中的活动可以编辑；把名额改到小于已报名人数会被拒绝。只能编辑本院活动（跨院按 404 防探测）。
     *
     * @param id  活动 ID（路径参数，必填，取值 ≥1）
     * @param dto 活动入参（JSON 请求体，必填，字段同创建接口；collegeId 编辑时不生效，活动归属不随编辑变更）
     * @return 统一返回体（data 恒为 null）；活动不存在或属他院 code=404；状态不允许或名额小于已报名人数 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "编辑活动")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid ActivityCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑活动 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:manage 权限（学生管理员/管理员）。
    /**
     * 发布活动
     *
     * 草稿 → 报名中：发布后本院学生可见并可报名；报名截止时间已过的草稿不允许发布（第 43 课：只能发布本院活动）。
     *
     * @param id 活动 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；活动不存在或属他院 code=404；状态机不允许或截止时间已过 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "发布活动")
    @PutMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布活动 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityService.publish(id);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:manage 权限（学生管理员/管理员）。
    /**
     * 取消活动
     *
     * 任意非终态（草稿/报名中/报名结束/进行中）都可取消；已结束或已取消的活动不能再取消（第 43 课：只能取消本院活动）。
     *
     * @param id 活动 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；活动不存在或属他院 code=404；已是终态 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "取消活动")
    @PutMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[取消活动 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityService.cancel(id);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:manage 权限（学生管理员/管理员）。
    /**
     * 删除活动
     *
     * 草稿或已取消的活动可以删除（软删，进入回收站可恢复）；其他已发布状态请先「取消活动」（第 43 课：只能删本院活动）。
     *
     * @param id 活动 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；活动不存在或属他院 code=404；非草稿/已取消 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "删除活动")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除活动 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:signup:list 权限（学生管理员/管理员）。
    /**
     * 查询报名名单
     *
     * 按报名先后升序返回，含学号/姓名/班级，供现场点名或导出使用（第 43 课：只能看本院活动的名单）。
     *
     * @param id    活动 ID（路径参数，必填，取值 ≥1；名单只按路径上的活动查，不接受在 query 里换活动）
     * @param query 查询条件（查询参数）：keyword 学生姓名/学号模糊匹配（可空）；
     *              status 报名状态筛选（可空，1已报名 2已取消 3已签到）；pageNum 页码（默认 1）；pageSize 每页条数（默认 10，上限 100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 `SignupVO`；非管理者 code=403；活动不存在或属他院 code=404
     */
    @SaCheckPermission("activity:signup:list")
    @GetMapping("/{id}/signups")
    public Result<PageResult<SignupVO>> signupPage(@PathVariable @Min(1) Long id,
                                                   @ModelAttribute SignupQuery query,
                                                   HttpServletRequest request) {
        query.setActivityId(id);   // 路径参数优先：名单只能按路径上的活动查，不接受前端在 query 里换活动
        log.info("用户[{}] 请求[查询报名名单 activityId={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(activityService.signupPage(query));
    }

    // ===== 活动浏览 =====

    // 权限：需登录且拥有 activity:list 权限（所有角色均可浏览）。
    /**
     * 分页查询活动
     *
     * 管理者（学生管理员/管理员）能看到草稿与已取消；其余角色只能看到非草稿、非已取消的活动。
     * 第 43 课院级收口：非 admin 一律只看"本院活动池"（admin 系统兜底看全校）。
     *
     * @param query 查询条件（查询参数，均可空）：keyword 标题模糊匹配；category 类别（1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它）；
     *              status 状态（0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消）；pageNum 页码（默认 1）；pageSize 每页条数（默认 10，上限 100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 `ActivityVO`（含类别/状态文案、发布人姓名与主办学院）
     */
    @SaCheckPermission("activity:list")
    @GetMapping("/page")
    public Result<PageResult<ActivityVO>> page(@ModelAttribute ActivityQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询活动], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(activityService.page(query));
    }

    // 权限：需登录且拥有 activity:list 权限（所有角色均可浏览）。
    /**
     * 查询活动详情
     *
     * 学生视角会额外返回 signedUp（本人是否已报名）与 mySignupStatus（本人报名状态）。
     *
     * @param id 活动 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体，data 为 `ActivityVO`；活动不存在、对学生不可见（草稿/已取消）或属他院（第 43 课防探测）code=404
     */
    @SaCheckPermission("activity:list")
    @GetMapping("/{id}")
    public Result<ActivityVO> getById(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询活动详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(activityService.findById(id));
    }

    // ===== 学生报名（学生本人）=====

    // 权限：需登录且拥有 activity:signup 权限（学生/学生管理员）。
    /**
     * 活动报名
     *
     * 仅「报名中」且未过截止时间的活动可报名；名额满、重复报名都会被拒绝。
     * 第 43 课院级收口：学生只能报本院活动——跨院活动按"活动不存在"返回（防探测）。
     * 第 60 课：活动开放了 PU 档位时**必须选一个身份**（body: `{puRoleId}`），
     * 按所选档位计分；未开放档位的活动忽略该参数，按活动兜底单值计分。
     *
     * @param id 活动 ID（路径参数，必填，取值 ≥1）
     * @param dto 报名入参（可空）：puRoleId 参加身份档位；活动开放了档位却没传 code=400
     * @return 统一返回体（data 恒为 null）；非学生 code=403；活动不存在或属他院 code=404；
     *         状态不允许/已截止/名额已满/重复报名/未选身份或身份不在开放范围 code=400
     */
    @SaCheckPermission("activity:signup")
    @OperationLog(module = "活动管理", action = "活动报名")
    @PostMapping("/{id}/signup")
    public Result<Void> signup(@PathVariable @Min(1) Long id,
                               @RequestBody(required = false) SignupCreate dto,
                               HttpServletRequest request) {
        Long puRoleId = dto == null ? null : dto.getPuRoleId();
        log.info("用户[{}] 请求[活动报名 activityId={} puRoleId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, puRoleId, IPUtils.getClientIp(request));
        activityService.signup(id, puRoleId);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:signup 权限（学生/学生管理员）。
    /**
     * 取消报名
     *
     * 取消后名额立即释放给其他学生；活动一旦开始（进行中/已结束）就不能再取消。
     *
     * @param id 活动 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；非学生 code=403；未报名/活动已开始 code=400；活动属他院（第 43 课防探测）code=404
     */
    @SaCheckPermission("activity:signup")
    @OperationLog(module = "活动管理", action = "取消报名")
    @PutMapping("/{id}/signup/cancel")
    public Result<Void> cancelSignup(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[取消报名 activityId={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityService.cancelSignup(id);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:signup 权限（学生/学生管理员）。
    /**
     * 查询我的报名
     *
     * 只返回当前登录学生自己的报名（数据范围在 Service 内部按登录态推导，前端传什么都没用）；
     * 第 43 课院级收口：只出现在本院活动池的报名。
     *
     * @param query 查询条件（查询参数，均可空）：keyword 活动标题模糊匹配；category 类别；status 活动状态；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10，上限 100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 `ActivityVO`
     *         （每行带 mySignupStatus：1已报名 2已取消 3已签到）；非学生 code=403
     */
    @SaCheckPermission("activity:signup")
    @GetMapping("/my-signups")
    public Result<PageResult<ActivityVO>> mySignups(@ModelAttribute ActivityQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询我的报名], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(activityService.mySignups(query));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 活动管理回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<ActActivity>> recycleActActivityPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[活动管理回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(activityService.recycleActActivityPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 活动管理回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "活动管理", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreActActivity(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[活动管理回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityService.restoreActActivity(id);
        return Result.success();
    }

    // 权限：仅 admin 角色可以永久删除回收站活动。
    /**
     * 彻底删除回收站活动
     *
     * @param id 活动 ID
     * @param request HTTP 请求，用于记录客户端地址
     * @return 删除结果；存在 PU 审计流水时返回 400
     */
    @SaCheckRole("admin")
    @OperationLog(module = "活动管理", action = "彻底删除活动")
    @DeleteMapping("/{id}/recycle/hard")
    public Result<Void> hardDeleteRecycledActivity(@PathVariable Long id, HttpServletRequest request) {
        activityService.hardDeleteRecycledActivity(id);
        log.info("用户[{}]彻底删除回收站活动 id={}, IP={}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success();
    }

}
