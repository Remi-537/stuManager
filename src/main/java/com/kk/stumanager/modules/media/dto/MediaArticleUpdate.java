package com.kk.stumanager.modules.media.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 宣传作品编辑入参（第 48 课）：全部可选，null=不修改该字段。
 *
 * 数值类计数（read/like/…）语义是"绝对值不是增量"——传 null 保持原值，
 * 想把某项清零需显式传 0，所以这里不能复用 Create 的"null→默认 0"逻辑。
 */
@Data
public class MediaArticleUpdate {

    /** 平台 ID（可空=不换平台；改了会重新校验并刷新 platform_name 快照） */
    /** 业务字段：platformId */
    private Long platformId;

    /** 标题（可空=不修改） */
    /** 业务字段：title */
    @Size(max = 200, message = "标题最长 200 个字符")
    private String title;

    /** 级别（可空=不修改） */
    /** 业务字段：level */
    @Size(max = 20, message = "级别最长 20 个字符")
    private String level;

    /** 发布时间（可空=不修改） */
    /** 业务字段：publishTime */
    private LocalDate publishTime;

    /** 作品链接（可空=不修改；传空串=清空） */
    /** 业务字段：url */
    @Size(max = 500, message = "链接最长 500 个字符")
    private String url;

    /** 作者（可空=不修改） */
    /** 业务字段：author */
    @Size(max = 200, message = "作者最长 200 个字符")
    private String author;

    /** 内容简介（可空=不修改） */
    /** 业务字段：content */
    @Size(max = 500, message = "简介最长 500 个字符")
    private String content;

    /** 佐证图片地址（可空=不修改） */
    /** 业务字段：coverImage */
    @Size(max = 500, message = "图片地址最长 500 个字符")
    private String coverImage;

    /** 阅读量（可空=不修改） */
    /** 业务字段：readCount */
    @Min(value = 0, message = "阅读量不能为负")
    private Integer readCount;

    /** 点赞数（可空=不修改） */
    /** 业务字段：likeCount */
    @Min(value = 0, message = "点赞数不能为负")
    private Integer likeCount;

    /** 在看数（可空=不修改） */
    /** 业务字段：watchCount */
    @Min(value = 0, message = "在看数不能为负")
    private Integer watchCount;

    /** 评论数（可空=不修改） */
    /** 业务字段：commentCount */
    @Min(value = 0, message = "评论数不能为负")
    private Integer commentCount;

    /** 考核分值（可空=不修改） */
    /** 业务字段：score */
    @DecimalMin(value = "0", message = "考核分值不能为负")
    @DecimalMax(value = "999.99", message = "考核分值最大 999.99")
    @Digits(integer = 3, fraction = 2, message = "考核分值最多两位小数")
    private BigDecimal score;

    /** 备注（可空=不修改） */
    /** 备注 */
    @Size(max = 500, message = "备注最长 500 个字符")
    private String remark;
}
