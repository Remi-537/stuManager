package com.kk.stumanager.modules.keyed.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 重点关注入参（新建与编辑共用）
 *
 * 编辑时 studentId 不可改（学生归属变了应解除旧档另建新档）。
 */
@Data
public class KeyedCaseCreate {

    /** 学生档案ID（必填；辅导员只能为本班学生建档） */
    /** 学生档案ID */
    @NotNull(message = "学生不能为空")
    @Min(value = 1, message = "学生不合法")
    private Long studentId;

    /** 关注类别（必填）：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他 */
    /** 业务字段：category */
    @NotNull(message = "关注类别不能为空")
    @Min(value = 1, message = "关注类别不合法")
    @Max(value = 7, message = "关注类别不合法")   // 第 73 课：7 类建档口径
    private Integer category;

    /** 关注等级（必填）：1一般 2重点 3紧急 */
    /** 业务字段：level */
    @NotNull(message = "关注等级不能为空")
    @Min(value = 1, message = "关注等级不合法")
    @Max(value = 3, message = "关注等级不合法")   // 整改 M-13：1一般/2重点/3紧急
    private Integer level;

    /** 建档原因（必填，最长 1000 个字符） */
    /** 失败原因 */
    @NotBlank(message = "建档原因不能为空")
    @Size(max = 1000, message = "建档原因最长 1000 个字符")
    private String reason;

    /**
     * 建档附件（可空，最多 10 个）：元素 name/url/size 由 /file/upload 原样返回。
     * 编辑时传 null 表示不改附件；传数组（含空数组）表示整体替换。
     */
    @Size(max = 10, message = "最多上传 10 个附件")
    private List<KeyedAttachmentInput> attachments;
}
