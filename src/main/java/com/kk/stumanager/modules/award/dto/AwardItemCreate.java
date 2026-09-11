package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 奖项新建/编辑入参
 *
 * assessSchemeId / maxClassRank / maxCollegeRank 为 null 表示「不做该项要求」——
 * null 在业务上是有意义的值（不限），不是漏填，所以不加 @NotNull。
 */
@Data
public class AwardItemCreate {

    /** 奖项ID（新建时不传，编辑时传原 ID） */
    private Long id;

    /** 奖项名称（必填，最长 100 个字符） */
    @NotBlank(message = "奖项名称不能为空")
    @Size(max = 100, message = "奖项名称最长 100 个字符")
    private String itemName;

    /** 奖项类型（必填）：1奖学金 2荣誉称号 3单项奖 */
    @NotNull(message = "奖项类型不能为空")
    @Min(value = 1, message = "奖项类型不合法")
    private Integer itemType;

    /** 奖项级别（必填）：1国家级 2省级 3校级 4院级 */
    @NotNull(message = "奖项级别不能为空")
    @Min(value = 1, message = "奖项级别不合法")
    private Integer awardLevel;

    /** 奖金金额（必填，≥0；荣誉称号填 0） */
    @NotNull(message = "奖金金额不能为空")
    @DecimalMin(value = "0", message = "奖金金额不能为负")
    private BigDecimal amount;

    /** 名额（必填，≥1；定名单时按名额竞争取前 N 名） */
    @NotNull(message = "名额不能为空")
    @Min(value = 1, message = "名额至少为 1")
    private Integer quota;

    /** 评选学年（必填），如 2025-2026 */
    @NotBlank(message = "评选学年不能为空")
    @Size(max = 20, message = "评选学年最长 20 个字符")
    private String academicYear;

    /** 主办学院（可空：院长/书记建奖自动落本院；admin 必传，否则 400） */
    private Long collegeId;

    /** 申报开始日期（必填，格式 yyyy-MM-dd） */
    @NotNull(message = "申报开始日期不能为空")
    private LocalDate applyStart;

    /** 申报截止日期（必填，格式 yyyy-MM-dd，须晚于开始日期） */
    @NotNull(message = "申报截止日期不能为空")
    private LocalDate applyEnd;

    /** 综测方案ID（可空；null = 不要求综测排名） */
    private Long assessSchemeId;

    /** 班级排名要求（可空；null = 不限，非空时须 ≥1） */
    @Min(value = 1, message = "班级排名要求至少为 1")
    private Integer maxClassRank;

    /** 学院排名要求（可空；null = 不限，非空时须 ≥1） */
    @Min(value = 1, message = "学院排名要求至少为 1")
    private Integer maxCollegeRank;

    /** 是否要求无未解除处分（必填）：0否 1是 */
    @NotNull(message = "处分限制不能为空")
    private Integer requireNoDiscipline;

    /** 是否要求已通过困难认定（必填）：0否 1是 */
    @NotNull(message = "困难认定要求不能为空")
    private Integer requireDifficulty;

    /** 评选说明（可空，最长 500 个字符） */
    @Size(max = 500, message = "评选说明最长 500 个字符")
    private String remark;
}
