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
    /** 记录ID */
    private Long id;

    /** 平台 ID */
    /** 业务字段：platformId */
    private Long platformId;

    /** 平台名称（登记时快照，联表不再依赖字典表名） */
    /** 业务字段：platformName */
    private String platformName;

    /** 归属学院 ID */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 归属学院名称（联表 edu_college 带出） */
    /** 学院名称 */
    private String collegeName;

    /** 标题 */
    /** 业务字段：title */
    private String title;

    /** 级别（字符串） */
    /** 业务字段：level */
    private String level;

    /** 发布时间 */
    /** 业务字段：publishTime */
    private LocalDate publishTime;

    /** 作品链接 */
    /** 业务字段：url */
    private String url;

    /** 作者 */
    /** 业务字段：author */
    private String author;

    /** 内容简介 */
    /** 业务字段：content */
    private String content;

    /** 佐证图片地址 */
    /** 业务字段：coverImage */
    private String coverImage;

    /** 阅读量 */
    /** 业务字段：readCount */
    private Integer readCount;

    /** 点赞数 */
    /** 业务字段：likeCount */
    private Integer likeCount;

    /** 在看数 */
    /** 业务字段：watchCount */
    private Integer watchCount;

    /** 评论数 */
    /** 业务字段：commentCount */
    private Integer commentCount;

    /** 考核分值 */
    /** 业务字段：score */
    private BigDecimal score;

    /** 备注 */
    /** 备注 */
    private String remark;

    /** 登记人姓名（联表 sys_user.real_name 带出） */
    /** 业务字段：creatorName */
    private String creatorName;

    /** 登记时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
