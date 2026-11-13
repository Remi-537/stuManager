package com.kk.stumanager.modules.party.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
import com.kk.stumanager.common.excel.TemplateSheet;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.party.dto.PartyImportBranchRow;
import com.kk.stumanager.modules.party.dto.PartyImportInstructionRow;
import com.kk.stumanager.modules.party.dto.PartyImportMode;
import com.kk.stumanager.modules.party.dto.PartyImportPreviewVO;
import com.kk.stumanager.modules.party.dto.PartyImportResultVO;
import com.kk.stumanager.modules.party.dto.PartyImportRow;
import com.kk.stumanager.modules.party.dto.PartyImportStageRow;
import com.kk.stumanager.modules.party.entity.PartyDerivedIdentity;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.service.PartyImportService;
import com.kk.stumanager.modules.party.service.PartyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * 党员档案批量导入。
 *
 * <p>权限沿用 party:profile:add（与服务层辅导员/书记/院长角色闸叠加），不新增菜单权限。</p>
 */
@Slf4j
@RestController
@RequestMapping("/party/import")
public class PartyImportController {

    private final PartyImportService partyImportService;
    private final PartyService partyService;

    public PartyImportController(PartyImportService partyImportService, PartyService partyService) {
        this.partyImportService = partyImportService;
        this.partyService = partyService;
    }

    /**
     * 下载党员档案导入模板（含党员档案 / 填写说明 / 支部参照 / 阶段参照）。
     */
    @SaCheckPermission("party:profile:add")
    @GetMapping("/template")
    public void template(HttpServletResponse response) throws IOException {
        PartyImportRow sample = new PartyImportRow();
        sample.setPersonTypeText("学生");
        sample.setUserNo("20240101");
        sample.setName("张三");
        sample.setStageText("预备党员");
        sample.setBranchName("计算机学院学生第一党支部");
        sample.setJoinDateText("2024-06-01");
        sample.setRemark("示例行，导入前请删除");

        List<TemplateSheet> sheets = List.of(
                new TemplateSheet("党员档案", PartyImportRow.class, List.of(sample)),
                new TemplateSheet("填写说明", PartyImportInstructionRow.class, instructions()),
                new TemplateSheet("支部参照", PartyImportBranchRow.class, branchRows()),
                new TemplateSheet("阶段参照", PartyImportStageRow.class, stageRows())
        );
        ExcelTemplateUtils.writeWorkbook(response, "党员档案导入模板.xlsx", sheets);
    }

    /**
     * 导入预览：只校验不写库。
     */
    @SaCheckPermission("party:profile:add")
    @PostMapping("/preview")
    public Result<PartyImportPreviewVO> preview(@RequestParam("file") MultipartFile file,
                                                @RequestParam(defaultValue = "SKIP_EXISTING") String mode,
                                                HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[党员档案导入预览 文件={} 大小={}B mode={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(),
                mode, IPUtils.getClientIp(request));
        return Result.success(partyImportService.preview(file.getInputStream(), PartyImportMode.from(mode)));
    }

    /**
     * 正式导入：整批事务，全部通过才写库。
     */
    @SaCheckPermission("party:profile:add")
    @OperationLog(module = "党员档案", action = "批量导入党员档案")
    @PostMapping("/commit")
    public Result<PartyImportResultVO> commit(@RequestParam("file") MultipartFile file,
                                              @RequestParam(defaultValue = "SKIP_EXISTING") String mode,
                                              HttpServletRequest request) throws IOException {
        log.info("用户[{}] 请求[党员档案导入提交 文件={} 大小={}B mode={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(),
                mode, IPUtils.getClientIp(request));
        return Result.success(partyImportService.commit(file.getInputStream(), PartyImportMode.from(mode)));
    }

    private List<PartyImportBranchRow> branchRows() {
        return partyService.branchOptions().stream().map(name -> {
            PartyImportBranchRow row = new PartyImportBranchRow();
            row.setBranchName(name);
            return row;
        }).toList();
    }

    private static List<PartyImportStageRow> stageRows() {
        return Arrays.stream(PartyStage.values()).map(stage -> {
            PartyImportStageRow row = new PartyImportStageRow();
            row.setStageCode(stage.getCode());
            row.setStageText(stage.getText());
            row.setIdentityText(PartyDerivedIdentity.fromStage(stage.getCode()).getText());
            return row;
        }).toList();
    }

    private static List<PartyImportInstructionRow> instructions() {
        return List.of(
                row("导入范围", "只导入系统中已有人员的党员档案，不新建登录账号或学生档案。"),
                row("人员类型", "填 学生/教师 或 2/1；留空默认学生。"),
                row("学号/工号", "必填。学生填学号，教师填工号；系统按编号匹配已有人员。"),
                row("姓名", "必填。须与系统记录一致（忽略空格与全半角差异），用于防止编号填错串档案。"),
                row("当前阶段", "填阶段名称或 1~6：入党申请=1、入党积极分子=2、发展对象=3、预备党员的接收=4、预备党员=5、正式党员=6。名单中的“预备党员”填 5，“正式党员”填 6。"),
                row("支部名称", "可空；可复制“支部参照”页中的名称。"),
                row("入党日期", "可空，格式 yyyy-MM-dd（也支持 yyyy/M/d、yyyyMMdd）。"),
                row("备注", "可空，最长 500 个字符。"),
                row("导入效果", "系统新建入党档案，并把当前阶段之前的阶段补录为“已通过”；当前阶段为进行中，阶段 6 直接登记为正式党员。"),
                row("已有档案", "默认跳过已存在入党档案的人员；选择“仅新增”时，已存在人员会报错并阻止整批提交。"),
                row("已删除档案", "如人员存在回收站中的已删除入党档案，请先恢复或彻底删除后再导入。"),
                row("数据范围", "辅导员仅能导入本班学生；书记/院长仅能导入本院人员；管理员不限。"),
                row("格式", "不要改表头、不要合并单元格、不要加公式；空行会被忽略；单次最多 2000 行。")
        );
    }

    private static PartyImportInstructionRow row(String item, String content) {
        PartyImportInstructionRow row = new PartyImportInstructionRow();
        row.setItem(item);
        row.setContent(content);
        return row;
    }
}
