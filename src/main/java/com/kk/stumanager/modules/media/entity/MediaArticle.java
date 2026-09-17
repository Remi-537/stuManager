package com.kk.stumanager.modules.media.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学院宣传作品实体（第 48 课）。
 *
 * 两个刻意的冗余字段：
 * ① platformName —— 平台名称快照：字典改名/停用都不能篡改历史登记的统计口径；
 * ② collegeId —— 登记人所属学院：宣传作品是院级资产，数据权限按它过滤
 *    （第 43 课"院级收口"口径；作品表没有班级维度，辅导员同样看本院）。
 */
@Data
public class MediaArticle {

    /** 主键 ID */
    private Long id;

    /** 平台 ID → media_platform.id */
    private Long platformId;

    /** 平台名称快照（服务端按 platformId 查出后写入，不信任前端） */
    private String platformName;

    /** 归属学院（服务端取登记人学院，前端不可指定） */
    private Long collegeId;

    /** 标题 */
    private String title;

    /** 级别：国家级/省级/市级/校级等（字符串存储，暂不枚举） */
    private String level;

    /** 发布时间 */
    private LocalDate publishTime;

    /** 作品链接 */
    private String url;

    /** 作者，多人逗号分隔 */
    private String author;

    /** 内容简介 */
    private String content;

    /** 佐证图片地址（对接文件上传功能返回的 url） */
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

    /** 登记人（sys_user.id） */
    private Long creatorId;

    /** 逻辑删除：0正常 1已删除（回收站） */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 最近更新时间 */
    private LocalDateTime updateTime;
}