package com.kk.stumanager.modules.award.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 奖项新增/编辑入参。 */
@Data
public class AwardItemCreate {

    @NotBlank(message = "请填写奖项名称")
    @Size(max = 100, message = "奖项名称最长 100 字")
    private String itemName;

    /** 1奖学金 2荣誉称号 3其他 */
    @NotNull(message = "请选择奖项类型")
    @Min(value = 1, message = "奖项类型只能为 1~3")
    @Max(value = 3, message = "奖项类型只能为 1~3")
    private Integer itemType;

    @NotBlank(message = "请选择所属学年")
    @Pattern(regexp = "^\\d{4}-\\d{4}$", message = "学年格式应为 2026-2027")
    private String academicYear;

    /** 名额，0=不限 */
    @Min(value = 0, message = "名额不能为负")
    private Integer quota;

    @DecimalMin(value = "0", message = "金额不能为负")
    private BigDecimal amount;

    @NotNull(message = "请选择申报开始时间")
    private LocalDateTime applyStart;

    @NotNull(message = "请选择申报截止时间")
    private LocalDateTime applyEnd;

    @DecimalMin(value = "0", message = "最低 PU 不能为负")
    private BigDecimal minPu;

    @Min(value = 1, message = "活动类别只能为 1~9")
    @Max(value = 9, message = "活动类别只能为 1~9")
    private Integer requireActivityCategory;

    @Min(value = 0, message = "活动次数不能为负")
    private Integer requireActivityCount;

    @Min(value = 1, message = "组织职务码只能为 1~5")
    @Max(value = 5, message = "组织职务码只能为 1~5")
    private Integer requireOrgRole;

    /** 1班排 2院排 */
    @Min(value = 1, message = "排名口径只能为 1~2")
    @Max(value = 2, message = "排名口径只能为 1~2")
    private Integer requireAssessRankType;

    @Min(value = 1, message = "名次上限至少为 1")
    private Integer requireAssessRank;

    @Size(max = 10, message = "困难等级最长 10 字")
    private String requireDifficultyLevel;

    /** 0否 1是 */
    @Min(value = 0, message = "处分门槛只能为 0 或 1")
    @Max(value = 1, message = "处分门槛只能为 0 或 1")
    private Integer requireNoDiscipline;

    @Size(max = 255, message = "备注最长 255 字")
    private String remark;

    /** 主办学院：admin 必填；其他角色服务端强制本院，传了也会被忽略。 */
    private Long collegeId;
}
