package com.kk.stumanager.modules.aid.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.aid.dto.AidApplicationCreate;
import com.kk.stumanager.modules.aid.dto.AidApplicationQuery;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyCreate;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyQuery;
import com.kk.stumanager.modules.aid.dto.AidFundItemCreate;
import com.kk.stumanager.modules.aid.dto.AidFundItemQuery;
import com.kk.stumanager.modules.aid.dto.AidReviewCreate;
import com.kk.stumanager.modules.aid.service.AidService;
import com.kk.stumanager.modules.aid.vo.AidApplicationVO;
import com.kk.stumanager.modules.aid.vo.AidDifficultyApplyVO;
import com.kk.stumanager.modules.aid.vo.AidFundItemVO;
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
import com.kk.stumanager.modules.aid.entity.AidFundItem;
import org.springframework.web.bind.annotation.RequestParam;

/** 资助项目 */
@Slf4j
@Validated
@RestController
@RequestMapping("/aid")
public class AidController {

    private final AidService aidService;

    public AidController(AidService aidService) {
        this.aidService = aidService;
    }

    // ===== 资助项目 =====

    // 权限：需登录且拥有 aid:fund:list 权限（全员可见项目）。
    /**
     * 查询资助项目列表
     *
     * 分页返回，records 为当前页的资助项目。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 项目名称模糊匹配（可空）；
     *              fundType 项目类型筛选（可空，字典 fund_type 编码）；status 项目状态筛选（可空，0草稿 1报名中 2评审中 3已结束，不传=全部）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 AidFundItemVO（含项目名/类型/学年/名额/金额/起止日期与状态文案）
     */
    @SaCheckPermission("aid:fund:list")
    @GetMapping("/fund/page")
    public Result<PageResult<AidFundItemVO>> fundPage(@ModelAttribute AidFundItemQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[资助项目分页 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(aidService.fundPage(query));
    }

    // 权限：需登录且拥有 aid:fund:add 权限（管理员）。
    /**
     * 创建资助项目
     *
     * @param dto 创建入参（必填）：itemName 项目名称（必填，≤100 字符）；
     *            fundType 项目类型（必填，字典 fund_type：grant助学金/inspire励志奖学金/subsidy困难补助/reduction学费减免/loan助学贷款，≤50 字符）；
     *            academicYear 学年（必填，如 2025-2026，≤20 字符）；quota 名额（必填，取值 0~100000）；
     *            amount 人均金额/元（必填，>0，整数最多 8 位、小数最多 2 位）；
     *            difficultyLevel 所需困难等级（可空，字典 difficulty_level：special特别困难/comparative比较困难/general一般困难，null=不限，≤50 字符）；
     *            startDate 申请开始日期（必填，格式 yyyy-MM-dd）；endDate 申请截止日期（必填，格式 yyyy-MM-dd，不能早于 startDate，否则 code=400）；
     *            remark 备注（可空，≤500 字符）
     * @return 统一返回体，data 为新项目 ID（初始状态=草稿 0）；截止日期早于开始日期时 code=400，越权 code=403
     */
    @SaCheckPermission("aid:fund:add")
    @OperationLog(module = "资助工作", action = "创建资助项目")
    @PostMapping("/fund")
    public Result<Long> createFundItem(@RequestBody @Valid AidFundItemCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[创建资助项目 name={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getItemName(), IPUtils.getClientIp(request));
        return Result.success(aidService.createFundItem(dto));
    }

    // 权限：需登录且拥有 aid:fund:update 权限（管理员）。
    /**
     * 编辑资助项目
     *
     * 仅草稿状态可编辑。
     *
     * @param id  项目 ID（必填，路径参数，取值 ≥1）
     * @param dto 可编辑字段（必填，同创建接口字段与约束）：itemName/fundType/academicYear/quota/amount/difficultyLevel/startDate/endDate/remark
     * @return 统一返回体（data 恒为 null）；项目不存在 code=404，非草稿状态 code=400，截止日期早于开始日期或开始日期为空 code=400
     */
    @SaCheckPermission("aid:fund:update")
    @OperationLog(module = "资助工作", action = "编辑资助项目")
    @PutMapping("/fund/{id}")
    public Result<Void> updateFundItem(@PathVariable @Min(1) Long id,
                                       @RequestBody @Valid AidFundItemCreate dto,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑资助项目 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        aidService.updateFundItem(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 aid:fund:delete 权限（管理员）。
    /**
     * 删除资助项目
     *
     * 逻辑删除；已有学生申请该项目时禁止删除。
     *
     * @param id 项目 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；已有学生申请该项目时 code=400，项目不存在时 code=404
     */
    @SaCheckPermission("aid:fund:delete")
    @OperationLog(module = "资助工作", action = "删除资助项目")
    @DeleteMapping("/fund/{id}")
    public Result<Void> deleteFundItem(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除资助项目 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        aidService.deleteFundItem(id);
        return Result.success();
    }

    // 权限：需登录且拥有 aid:fund:operate 权限（管理员）。
    /**
     * 发布资助项目
     *
     * 状态由草稿流转为报名中。
     *
     * @param id 项目 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；项目不存在 code=404，状态非草稿（非法流转）时 code=400
     */
    @SaCheckPermission("aid:fund:operate")
    @OperationLog(module = "资助工作", action = "发布资助项目")
    @PutMapping("/fund/{id}/publish")
    public Result<Void> publishFundItem(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布资助项目 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        aidService.publishFundItem(id);
        return Result.success();
    }

    // 权限：需登录且拥有 aid:fund:operate 权限（管理员）。
    /**
     * 开始评审
     *
     * 状态由报名中流转为评审中，须已过申请截止日期。
     *
     * @param id 项目 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；项目不存在 code=404，申请尚未截止或状态非"报名中"时 code=400
     */
    @SaCheckPermission("aid:fund:operate")
    @OperationLog(module = "资助工作", action = "开始评审")
    @PutMapping("/fund/{id}/start-review")
    public Result<Void> startReview(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始评审 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        aidService.startReview(id);
        return Result.success();
    }

    // 权限：需登录且拥有 aid:fund:operate 权限（管理员）。
    /**
     * 结束资助项目
     *
     * 状态由评审中流转为已结束。
     *
     * @param id 项目 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；项目不存在 code=404，状态非"评审中"时 code=400
     */
    @SaCheckPermission("aid:fund:operate")
    @OperationLog(module = "资助工作", action = "结束资助项目")
    @PutMapping("/fund/{id}/finish")
    public Result<Void> finishFundItem(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[结束资助项目 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        aidService.finishFundItem(id);
        return Result.success();
    }

    // ===== 困难认定 =====

    // 权限：需登录且拥有 aid:difficulty:apply 权限（学生）；已有进行中的认定时 code=400。
    /**
     * 申请困难认定
     *
     * @param dto 申请入参（必填）：reason 申请理由（必填，≤1000 字符）；
     *            studentId 学生档案 ID（可空，教师代申请时必传且 ≥1，目标学生须在本人数据范围内；学生本人申请不传，由登录态推导）；
     *            attachments 证明材料（可空，最多 10 个，元素 {name,url,size}，url 须为 /file/upload 原样返回）
     * @return 统一返回体，data 为新申请 ID（初始状态=待评议 0）；已有进行中的认定时 code=400，非学生本人/越权代申请时 code=403，代申请目标学生不存在时 code=404
     */
    @SaCheckPermission("aid:difficulty:apply")
    @OperationLog(module = "资助工作", action = "申请困难认定")
    @PostMapping("/difficulty")
    public Result<Long> applyDifficulty(@RequestBody @Valid AidDifficultyApplyCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[申请困难认定], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(aidService.applyDifficulty(dto));
    }

    // 权限：需登录且拥有 aid:difficulty:list 权限。
    /**
     * 查询困难认定列表
     *
     * 分页返回，records 为当前页的困难认定申请。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配（可空）；
     *              status 认定状态筛选（可空，0待评议 1待学院审核 2已认定 3未通过，不传=全部）；
     *              filterCollegeId 学院筛选（可空，仅前端筛选用）；filterClassId 班级筛选（可空，仅前端筛选用）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 AidDifficultyApplyVO（含学生姓名/班级/等级与状态文案）；
     *         数据范围限定为 dean/书记本院、辅导员本班、学生本人
     */
    @SaCheckPermission("aid:difficulty:list")
    @GetMapping("/difficulty/page")
    public Result<PageResult<AidDifficultyApplyVO>> difficultyPage(@ModelAttribute AidDifficultyApplyQuery query,
                                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[困难认定列表 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(aidService.difficultyPage(query));
    }

    // ===== 资助申请 =====

    // 权限：需登录且拥有 aid:apply:apply 权限（学生）。
    /**
     * 申请资助
     *
     * 资格校验：项目处于报名中、在申请窗口期内、困难等级满足要求、同一项目未重复申请。
     * 通过后按提交时的项目金额与本人困难等级保存快照。
     *
     * @param dto 申请入参（必填）：fundItemId 资助项目 ID（必填，取值 ≥1，项目须为"报名中"且在申请窗口期内）；
     *            reason 申请理由（必填，≤1000 字符）；
     *            attachments 证明材料（可空，最多 10 个，元素 {name,url,size}，url 须为 /file/upload 原样返回）
     * @return 统一返回体，data 为新申请 ID（初始状态=待评议 0）；项目不存在时 code=404；项目非报名中/不在申请窗口期/困难等级不满足/同项目重复申请时 code=400；非学生提交时 code=403
     */
    @SaCheckPermission("aid:apply:apply")
    @OperationLog(module = "资助工作", action = "申请资助")
    @PostMapping("/apply")
    public Result<Long> applyAid(@RequestBody @Valid AidApplicationCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[申请资助 fundItemId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getFundItemId(), IPUtils.getClientIp(request));
        return Result.success(aidService.applyAid(dto));
    }

    // 权限：需登录且拥有 aid:apply:list 权限。
    /**
     * 查询资助申请列表
     *
     * 分页返回，records 为当前页的资助申请。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配（可空）；
     *              fundItemId 资助项目筛选（可空，取值 ≥1）；status 申请状态筛选（可空，0待评议 1待学院审核 2待学院复审 3已通过 4未通过，不传=全部）；
     *              filterCollegeId 学院筛选（可空，仅前端筛选用）；filterClassId 班级筛选（可空，仅前端筛选用）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 AidApplicationVO（含学生姓名/项目名/金额与状态文案）；
     *         数据范围限定为 dean/书记本院、辅导员本班、学生本人
     */
    @SaCheckPermission("aid:apply:list")
    @GetMapping("/apply/page")
    public Result<PageResult<AidApplicationVO>> aidPage(@ModelAttribute AidApplicationQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[资助申请列表 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(aidService.aidPage(query));
    }

    // ===== 评审 =====

    // 权限：需登录且拥有 aid:review:add 权限（可由管理员在角色管理中授予任意教师）。
    /**
     * 提交评审
     *
     * 困难认定与奖助学金申请共用。
     *
     * @param dto 评审入参（必填）：bizType 业务类型（必填，取值 difficulty困难认定/aid奖助学金申请，其他值 code=400）；
     *            bizId 业务对象 ID（必填，取值 ≥1，须为当前级别待评审状态）；
     *            reviewLevel 评审级别（必填：困难认定按阶段 1/2/3；奖助学金申请为单级审核，固定传 1）；
     *            result 评审结论（必填，1通过 0不通过）；level 认定等级（可空，仅 bizType=difficulty 且学院审核通过时使用，字典 difficulty_level：special特别困难/comparative比较困难/general一般困难，≤50 字符）；
     *            opinion 评审意见（可空，≤500 字符）
     * @return 统一返回体（data 恒为 null）；级别不足 code=403，状态非法流转/名额已满/未知业务类型 code=400
     */
    @SaCheckPermission("aid:review:add")
    @OperationLog(module = "资助工作", action = "资助评审")
    @PostMapping("/review")
    public Result<Void> review(@RequestBody @Valid AidReviewCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[评审 bizType={} bizId={} level={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getBizType(), dto.getBizId(), dto.getReviewLevel(),
                IPUtils.getClientIp(request));
        aidService.review(dto);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 资助项目回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/fund/recycle/page")
    public Result<PageResult<AidFundItem>> recycleAidFundItemPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[资助项目回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(aidService.recycleAidFundItemPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 资助项目回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "资助项目", action = "回收站恢复")
    @PutMapping("/fund/recycle/{id}/restore")
    public Result<Void> restoreAidFundItem(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[资助项目回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        aidService.restoreAidFundItem(id);
        return Result.success();
    }

}