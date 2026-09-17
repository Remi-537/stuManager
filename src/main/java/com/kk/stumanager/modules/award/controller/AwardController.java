package com.kk.stumanager.modules.award.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardResultQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.service.AwardService;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import com.kk.stumanager.modules.award.vo.AwardResultVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.award.entity.AwardItem;

/** 奖项管理 */
@Slf4j
@Validated
@RestController
@RequestMapping("/award")
public class AwardController {

    private final AwardService awardService;

    public AwardController(AwardService awardService) {
        this.awardService = awardService;
    }

    // ===== 奖项 =====

    // 权限：需登录且拥有 award:item:list 权限。
    /**
     * 分页查询奖项
     *
     * 第 43 课"奖项院级化"：admin 看全量，其余角色只见本院（主办学院=所属学院）发布的奖项。
     *
     * @param query 查询条件（URL 查询串，全部可空）：itemType 奖项类型 1奖学金 2荣誉称号 3单项奖、
     *              status 状态 0草稿 1申报中 2学院初审中(历史) 3学院复审中(审核中) 4公示中 5已结束 6已取消、
     *              academicYear 评选学年（如 2025-2026）、keyword 奖项名称模糊、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 AwardItemVO（含类型/级别/名额/状态/申报期）
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/item/page")
    public Result<PageResult<AwardItemVO>> itemPage(@ModelAttribute AwardItemQuery query,
                                                    HttpServletRequest request) {
        log.info("用户[{}] 请求[奖项分页 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(awardService.itemPage(query));
    }

    // 权限：需登录且拥有 award:item:manage 权限（院长/管理员）。
    /**
     * 新建或编辑奖项
     *
     * id 为空为新建；编辑仅限草稿态奖项。
     *
     * @param dto 奖项入参（JSON 请求体，必填）：id 奖项ID（新建时为空）、itemName 奖项名称（必填，≤100 字）、
     *            itemType 类型 1奖学金 2荣誉称号 3单项奖（必填）、awardLevel 级别 1国家级 2省级 3校级 4院级（必填）、
     *            amount 奖金金额（必填，≥0，荣誉称号填 0）、quota 名额（必填，≥1）、
     *            academicYear 评选学年（必填，如 2025-2026）、applyStart 申报开始日期（必填，yyyy-MM-dd）、
     *            applyEnd 申报截止日期（必填，yyyy-MM-dd）、assessSchemeId 综测方案ID（可空，null=不要求排名）、
     *            maxClassRank 班级排名要求（可空，null=不限）、maxCollegeRank 学院排名要求（可空，null=不限）、
     *            requireNoDiscipline 要求无未解除处分 0否 1是（必填）、
     *            requireDifficulty 要求已通过困难认定 0否 1是（必填）、remark 评选说明（可空，≤500 字）
     * @return 统一返回体，data 为奖项 ID（新建=新ID；编辑=原ID）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "保存奖项")
    @PostMapping("/item")
    public Result<Long> itemSave(@RequestBody @Valid AwardItemCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[保存奖项 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getItemName(), IPUtils.getClientIp(request));
        return Result.success(awardService.itemSave(dto));
    }

    // 权限：需登录且拥有 award:item:manage 权限。
    /**
     * 删除奖项
     *
     * 仅草稿态且无申请记录时可删（引用保护）。
     *
     * @param id 奖项 ID（路径参数，必填，≥1；须为草稿态且无申请记录）
     * @return 统一返回体（data 恒为 null）；不存在/非草稿/已有申请 code=400
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "删除奖项")
    @DeleteMapping("/item/{id}")
    public Result<Void> itemDelete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemDelete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 award:item:manage 权限。
    /**
     * 发布奖项申报
     *
     * 草稿 → 申报中：校验申报起止日期合法后开放学生申请。
     *
     * @param id 奖项 ID（路径参数，必填，≥1；须为草稿态且申报起止日期合法）
     * @return 统一返回体（data 恒为 null）；非草稿/日期不合法 code=400
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "发布奖项")
    @PutMapping("/item/{id}/publish")
    public Result<Void> itemPublish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemPublish(id);
        return Result.success();
    }

    // 权限：需登录且拥有 award:item:manage 权限。
    /**
     * 开始审核
     *
     * 第 44 课项 9：单级审核——原"开始学院审核 + 开始学院复审"合并为这一个动作。
     * 申报中 → 学院复审中（历史停在学院初审中的奖项走旧边推进到学院复审中）。
     *
     * @param id 奖项 ID（路径参数，必填，≥1；须为「申报中」或历史「学院初审中」状态）
     * @return 统一返回体（data 恒为 null）；状态不符 code=400
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "开始审核")
    @PutMapping("/item/{id}/start-review")
    public Result<Void> itemStartReview(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始审核 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemStartReview(id);
        return Result.success();
    }

    // 权限：需登录且拥有 award:result:publish 权限（院长/书记）。
    /**
     * 定名单并进入公示
     *
     * 学院复审中 → 公示中：按名额竞争确定获奖名单。
     *
     * @param id 奖项 ID（路径参数，必填，≥1；须为「学院复审中」状态）
     * @return 统一返回体（data 恒为 null）；状态不符/无通过申请 code=400
     */
    @SaCheckPermission("award:result:publish")
    @OperationLog(module = "评奖评优", action = "定名单进入公示")
    @PutMapping("/item/{id}/publicity")
    public Result<Void> itemStartPublicity(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[定名单进入公示 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemStartPublicity(id);
        return Result.success();
    }

    // 权限：需登录且拥有 award:result:publish 权限。
    /**
     * 发文结束奖项
     *
     * 公示中 → 已结束：获奖结果生效并回填发文号。
     *
     * @param id    奖项 ID（路径参数，必填，≥1；须为「公示中」状态）
     * @param docNo 发文号（查询参数，必填，不能为空白；如「校学字〔2026〕8号」，回填到获奖结果）
     * @return 统一返回体（data 恒为 null）；状态不符/发文号为空 code=400
     */
    @SaCheckPermission("award:result:publish")
    @OperationLog(module = "评奖评优", action = "发文结束")
    @PutMapping("/item/{id}/finish")
    public Result<Void> itemFinish(@PathVariable @Min(1) Long id,
                                   @RequestParam @NotBlank(message = "发文号不能为空") String docNo,
                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[发文结束 id={} docNo={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, docNo, IPUtils.getClientIp(request));
        awardService.itemFinish(id, docNo);
        return Result.success();
    }

    // 权限：需登录且拥有 award:item:manage 权限。
    /**
     * 取消奖项
     *
     * 申报中/学院审核中/学院复审中 → 已取消；进入公示后不可取消。
     *
     * @param id 奖项 ID（路径参数，必填，≥1；须为申报中/学院审核中/学院复审中之一）
     * @return 统一返回体（data 恒为 null）；已公示及之后状态不可取消，code=400
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "取消奖项")
    @PutMapping("/item/{id}/cancel")
    public Result<Void> itemCancel(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[取消奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemCancel(id);
        return Result.success();
    }

    // ===== 申请 / 推荐 =====

    // 权限：需登录且拥有 award:apply:add 权限（学生自荐 / 辅导员推荐）。
    /**
     * 提交奖项申请或推荐
     *
     * 自动资格校验：综测排名、处分是否已解除、困难认定结果（跨模块查询）。
     *
     * @param dto 申请入参（JSON 请求体，必填）：itemId 奖项ID（必填，≥1，须为申报中的奖项）、
     *            studentId 学生档案ID（可空：学生自荐时由登录态推导，辅导员推荐时必填且须为本人带班学生）、
     *            applyType 申请方式 1自荐 2辅导员推荐（必填）、reason 申请理由（必填，≤1000 字）、
     *            materials 证明材料说明（可空，≤500 字）
     * @return 统一返回体，data 为新申请 ID（Long）；资格不符（排名/处分/困难认定）或重复申请 code=400
     */
    @SaCheckPermission("award:apply:add")
    @OperationLog(module = "评奖评优", action = "申请/推荐")
    @PostMapping("/application")
    public Result<Long> apply(@RequestBody @Valid AwardApplicationCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[申请奖项 item={} student={} type={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getItemId(), dto.getStudentId(),
                dto.getApplyType(), IPUtils.getClientIp(request));
        return Result.success(awardService.apply(dto));
    }

    // 权限：需登录且拥有 award:item:list 权限。
    /**
     * 分页查询奖项申请
     *
     * 数据权限：院长/书记本院、辅导员本班、学生本人。
     *
     * @param query 查询条件（URL 查询串，全部可空）：itemId 奖项ID（不传=全部奖项）、status 申请状态、
     *              keyword 学生姓名模糊、filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 AwardApplicationVO（含学生/奖项/申请方式/状态）
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/application/page")
    public Result<PageResult<AwardApplicationVO>> applicationPage(@ModelAttribute AwardApplicationQuery query,
                                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[申请分页 item={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getItemId(), IPUtils.getClientIp(request));
        return Result.success(awardService.applicationPage(query));
    }

    // ===== 审核 =====

    // 权限：需登录且拥有 award:review:handle 权限（院长/书记，业务最高院级）。
    /**
     * 审核奖项申请
     *
     * 第 44 课项 9 单级审核：书记/院长一次审批定结果。校验状态机并追加审核记录（append-only）。
     * 通过 → 复审通过(3，进入候选池，等待定名单)；驳回 → 复审驳回(4，终态)。
     *
     * @param dto 审核入参（JSON 请求体，必填）：applicationId 申请ID（必填，≥1；申请须为待审核 0 或历史学院通过 1）、
     *            reviewLevel 审核层级（历史字段，可空；单级审核后该字段无效，服务端忽略）、
     *            result 审核结论 1通过 2驳回（必填）、opinion 审核意见（可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；奖项不在审核阶段/申请状态不允许审核 code=400
     */
    @SaCheckPermission("award:review:handle")
    @OperationLog(module = "评奖评优", action = "审核申请")
    @PostMapping("/review")
    public Result<Void> review(@RequestBody @Valid AwardReviewCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[审核申请 app={} result={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getApplicationId(),
                dto.getResult(), IPUtils.getClientIp(request));
        awardService.review(dto);
        return Result.success();
    }

    // ===== 结果 =====

    // 权限：需登录且拥有 award:result:list 权限。
    /**
     * 分页查询获奖结果
     *
     * 数据权限：院长/书记本院、辅导员本班、学生本人且仅已公示。
     *
     * @param query 查询条件（URL 查询串，全部可空）：itemId 奖项ID（不传=全部）、
     *              status 结果状态 0待公示 1公示中 2已生效、keyword 学生姓名模糊、
     *              filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 AwardResultVO（含学生/奖项/名次/公示期/发文号）
     */
    @SaCheckPermission("award:result:list")
    @GetMapping("/result/page")
    public Result<PageResult<AwardResultVO>> resultPage(@ModelAttribute AwardResultQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[获奖结果分页 item={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getItemId(), IPUtils.getClientIp(request));
        return Result.success(awardService.resultPage(query));
    }

    // 权限：需登录且拥有 award:result:publish 权限（院长/书记）。
    /**
     * 开始公示获奖结果
     *
     * 结果状态 0待公示 → 1公示中；按奖项批量处理，同时写入公示起止日期。
     *
     * @param itemId 奖项 ID（路径参数，必填，≥1；须为「公示中」状态且已有定名单结果）
     * @return 统一返回体（data 恒为 null）；状态不符/无待公示结果 code=400
     */
    @SaCheckPermission("award:result:publish")
    @OperationLog(module = "评奖评优", action = "开始公示")
    @PutMapping("/result/{itemId}/publicize")
    public Result<Void> resultPublicize(@PathVariable @Min(1) Long itemId, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始公示 item={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), itemId, IPUtils.getClientIp(request));
        awardService.resultPublicize(itemId);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 奖项管理回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/item/recycle/page")
    public Result<PageResult<AwardItem>> recycleAwardItemPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[奖项管理回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(awardService.recycleAwardItemPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 奖项管理回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "奖项管理", action = "回收站恢复")
    @PutMapping("/item/recycle/{id}/restore")
    public Result<Void> restoreAwardItem(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[奖项管理回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.restoreAwardItem(id);
        return Result.success();
    }

}