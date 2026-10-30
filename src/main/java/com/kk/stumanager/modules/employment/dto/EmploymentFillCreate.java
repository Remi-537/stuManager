package com.kk.stumanager.modules.employment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 就业升学填报入参（学生本人，第 83 课）。
 *
 * 一人一年可多条协议（换单位/毁约重签）；「已就业」按申请/盖章日期推导协议阶段。
 */
@Data
public class EmploymentFillCreate {

    /** 毕业年份（必填，格式 yyyy） */
    @NotBlank(message = "毕业年份不能为空")
    @Pattern(regexp = "^\\d{4}$", message = "毕业年份格式应为 yyyy")
    private String graduateYear;

    /** 去向类型（必填）：1升学 2入伍 3已就业 4考公 5未就业 */
    @NotNull(message = "去向类型不能为空")
    @Min(value = 1, message = "去向类型取值 1~5")
    @Max(value = 5, message = "去向类型取值 1~5")
    private Integer agreementType;

    /** 单位名称（已就业/考公时填，可空，最长 200 个字符） */
    @Size(max = 200, message = "单位名称最长 200 个字符")
    private String companyName;

    /** 职位（已就业/考公时填，可空，最长 100 个字符） */
    @Size(max = 100, message = "职位最长 100 个字符")
    private String position;

    /** 录取院校（升学时填，可空，最长 200 个字符） */
    @Size(max = 200, message = "录取院校最长 200 个字符")
    private String schoolName;

    /** 录取专业（升学时填，可空，最长 100 个字符） */
    @Size(max = 100, message = "录取专业最长 100 个字符")
    private String major;

    /** 薪资（已就业时填，可空，≥0） */
    @DecimalMin(value = "0", message = "薪资不能为负")
    private BigDecimal salary;

    /** 单位性质（已就业时填，可空）：1个体工商户 2企业 3机关事业单位 4其他 */
    @Min(value = 1, message = "单位性质取值 1~4")
    @Max(value = 4, message = "单位性质取值 1~4")
    private Integer employerNature;

    /** 纸质协议申请日期（已就业时填，可空） */
    private LocalDate applyDate;

    /** 盖章上传日期（已就业时填，可空；有值即网签完成） */
    private LocalDate stampDate;

    /** 校内指导老师（已就业时填，可空，最长 50 个字符） */
    @Size(max = 50, message = "校内指导老师最长 50 个字符")
    private String teacherName;

    /** 备注（可空，最长 500 个字符） */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
