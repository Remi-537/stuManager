package com.kk.stumanager.modules.student.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.excel.ExcelTemplateUtils;
import com.kk.stumanager.common.excel.TemplateSheet;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.student.dto.OrgImportClassRow;
import com.kk.stumanager.modules.student.dto.OrgImportCollegeRow;
import com.kk.stumanager.modules.student.dto.OrgImportInstructionRow;
import com.kk.stumanager.modules.student.dto.OrgImportMajorRow;
import com.kk.stumanager.modules.student.dto.OrgImportMode;
import com.kk.stumanager.modules.student.dto.OrgImportPreviewVO;
import com.kk.stumanager.modules.student.dto.OrgImportResultVO;
import com.kk.stumanager.modules.student.service.ImportReferenceService;
import com.kk.stumanager.modules.student.service.OrgImportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 学院 / 专业 / 班级 三合一导入。
 *
 * <p>权限沿用 system:college:add（当前仅系统管理员具备），不额外新增菜单权限。</p>
 */
@Slf4j
@RestController
@RequestMapping("/edu/org-import")
public class OrgImportController {

    private final OrgImportService orgImportService;
    private final ImportReferenceService importReferenceService;
    private final ObjectMapper objectMapper;

    public OrgImportController(OrgImportService orgImportService,
                               ImportReferenceService importReferenceService,
                               ObjectMapper objectMapper) {
        this.orgImportService = orgImportService;
        this.importReferenceService = importReferenceService;
        this.objectMapper = objectMapper;
    }

    /**
     * 下载架构导入模板。
     *
     * <p>含 学院 / 专业 / 班级 / 填写说明 四个业务 Sheet，末尾自动附加“基础编码参照”页。</p>
     */
    @SaCheckPermission("system:college:add")
    @GetMapping("/template")
    public void template(HttpServletResponse response) throws IOException {
        OrgImportCollegeRow college = new OrgImportCollegeRow();
        college.setCollegeCode("GSIT");
        college.setCollegeName("信息学院");
        college.setSort("1");
        college.setStatusText("正常");

        OrgImportMajorRow major = new OrgImportMajorRow();
        major.setMajorCode("310203");
        major.setMajorName("软件工程技术");
        major.setCollegeCode("GSIT");
        major.setSort("1");
        major.setStatusText("正常");

        OrgImportClassRow clazz = new OrgImportClassRow();
        clazz.setClassCode("02532401");
        clazz.setClassName("24软件工程技术（本科）1班");
        clazz.setGrade("2024");
        clazz.setCollegeCode("GSIT");
        clazz.setMajorCode("310203");
        clazz.setCounselorNo("");
        clazz.setSort("1");
        clazz.setStatusText("正常");

        List<TemplateSheet> sheets = List.of(
                new TemplateSheet("学院", OrgImportCollegeRow.class, List.of(college)),
                new TemplateSheet("专业", OrgImportMajorRow.class, List.of(major)),
                new TemplateSheet("班级", OrgImportClassRow.class, List.of(clazz)),
                new TemplateSheet("填写说明", OrgImportInstructionRow.class, instructions())
        );
        ExcelTemplateUtils.writeWorkbook(response, "架构导入模板.xlsx", sheets, importReferenceService.list());
    }

    /**
     * 导入前预览：只校验，不写库。
     *
     * @param file Excel 模板
     * @param mode CREATE_ONLY / SKIP_EXISTING / UPSERT
     */
    @SaCheckPermission("system:college:add")
    @PostMapping("/preview")
    public Result<OrgImportPreviewVO> preview(@RequestParam("file") MultipartFile file,
                                              @RequestParam(defaultValue = "CREATE_ONLY") String mode,
                                              @RequestParam(required = false) String collegeMappings,
                                              HttpServletRequest request) throws IOException {
        Map<String, Long> mappings = parseMappings(collegeMappings);
        log.info("用户[{}] 请求[架构导入预览 文件={} 大小={}B mode={} 学院映射={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), mode,
                mappings.size(), IPUtils.getClientIp(request));
        return Result.success(orgImportService.preview(file.getInputStream(), OrgImportMode.from(mode), mappings));
    }

    /**
     * 正式导入：整批事务，全部通过才写库。
     */
    @SaCheckPermission("system:college:add")
    @OperationLog(module = "架构导入", action = "批量导入学院/专业/班级")
    @PostMapping("/commit")
    public Result<OrgImportResultVO> commit(@RequestParam("file") MultipartFile file,
                                            @RequestParam(defaultValue = "CREATE_ONLY") String mode,
                                            @RequestParam(required = false) String collegeMappings,
                                            HttpServletRequest request) throws IOException {
        Map<String, Long> mappings = parseMappings(collegeMappings);
        log.info("用户[{}] 请求[架构导入提交 文件={} 大小={}B mode={} 学院映射={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), file.getOriginalFilename(), file.getSize(), mode,
                mappings.size(), IPUtils.getClientIp(request));
        return Result.success(orgImportService.commit(file.getInputStream(), OrgImportMode.from(mode), mappings));
    }

    /** 解析前端传入的「缺失学院编码 → 实际学院 ID」JSON，空串视为无映射。 */
    private Map<String, Long> parseMappings(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        return objectMapper.readValue(json, new TypeReference<Map<String, Long>>() {
        });
    }

    private static List<OrgImportInstructionRow> instructions() {
        return List.of(
                row("导入顺序", "先填学院，再填专业，最后填班级；系统会按依赖顺序写入。"),
                row("编码", "学院/专业/班级编码均为 2~20 位，不能重复；创建后不可修改。"),
                row("专业", "专业必须填写所属学院编码，且该学院必须在本表或系统中存在。"),
                row("班级", "班级必须填写学院编码和专业编码，专业必须属于该学院。"),
                row("辅导员", "辅导员工号可空；填写时必须是系统中已存在的辅导员账号。"),
                row("状态", "填 正常/停用 或 0/1；留空默认正常。"),
                row("排序", "填不小于 0 的整数；留空默认 0。"),
                row("参照页", "“基础编码参照”页列出当前系统中的学院/专业/班级，可直接复制编码。"),
                row("格式", "不要合并单元格、不要改表头、不要加公式；空行会被忽略。")
        );
    }

    private static OrgImportInstructionRow row(String item, String content) {
        OrgImportInstructionRow row = new OrgImportInstructionRow();
        row.setItem(item);
        row.setContent(content);
        return row;
    }
}
