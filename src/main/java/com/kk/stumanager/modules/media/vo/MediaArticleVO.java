package com.kk.stumanager.modules.media.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 宣传作品列表/详情返回（第 48 课）。
 */
@Data
public class MediaArticleVO {

    /** 作品 ID */
    private Long id;

    /** 平台 ID */
    private Long platformId;

    /** 平台名称（登记时快照，联表不再依赖字典表名） */
    private String platformName;

    /** 归属学院 ID */
    private Long collegeId;

    /** 归属学院名称（联表 edu_college 带出） */
    private String collegeName;

    /** 标题 */
    private String title;

    /** 级别（字符串） */
    private String level;

    /** 发布时间 */
    private LocalDate publishTime;

    /** 作品链接 */
    private String url;

    /** 作者 */
    private String author;

    /** 内容简介 */
    private String content;

    /** 佐证图片地址 */
    private String coverImage;

    /** 阅读量 */
    private Integer readCount;

    /** 点赞数 */
    private Integer likeCount;

    /** 在看数 */
    private Integer watchCount;

    /** 评论数 */
    private Integer commentCount;

    /** 考核分值 */
    private BigDecimal score;

    /** 备注 */
    private String remark;

    /** 登记人姓名（联表 sys_user.real_name 带出） */
    private String creatorName;

    /** 登记时间 */
    private LocalDateTime createTime;
}
