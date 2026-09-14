package com.kk.stumanager.modules.media.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 宣传作品登记入参（第 48 课）。
 *
 * 前端可传 platformId，但 platform_name 快照、college_id、creator_id 一律服务端推导——
 * 身份与归属字段绝不信任请求体（全项目铁律）。
 */
@Data
public class MediaArticleCreate {

    /** 平台 ID（必填，须存在且启用） */
    @NotNull(message = "平台不能为空")
    private Long platformId;

    /** 标题（必填，≤200 字） */
    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题最长 200 个字符")
    private String title;

    /** 级别（可空，如国家级/省级/市级/校级，≤20 字） */
    @Size(max = 20, message = "级别最长 20 个字符")
    private String level;

    /** 发布时间（必填） */
    @NotNull(message = "发布时间不能为空")
    private LocalDate publishTime;

    /** 作品链接（可空，≤500） */
    @Size(max = 500, message = "链接最长 500 个字符")
    private String url;

    /** 作者，多人逗号分隔（可空，≤200） */
    @Size(max = 200, message = "作者最长 200 个字符")
    private String author;

    /** 内容简介（可空，≤500） */
    @Size(max = 500, message = "简介最长 500 个字符")
    private String content;

    /** 佐证图片地址（可空，≤500，取文件上传接口返回的 url） */
    @Size(max = 500, message = "图片地址最长 500 个字符")
    private String coverImage;

    /** 阅读量（可空默认 0） */
    @Min(value = 0, message = "阅读量不能为负")
    private Integer readCount;

    /** 点赞数（可空默认 0） */
    @Min(value = 0, message = "点赞数不能为负")
    private Integer likeCount;

    /** 在看数（可空默认 0） */
    @Min(value = 0, message = "在看数不能为负")
    private Integer watchCount;

    /** 评论数（可空默认 0） */
    @Min(value = 0, message = "评论数不能为负")
    private Integer commentCount;

    /** 考核分值（可空默认 0，0~999.99 两位小数） */
    @DecimalMin(value = "0", message = "考核分值不能为负")
    @DecimalMax(value = "999.99", message = "考核分值最大 999.99")
    @Digits(integer = 3, fraction = 2, message = "考核分值最多两位小数")
    private BigDecimal score;

    /** 备注（可空，≤500） */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
