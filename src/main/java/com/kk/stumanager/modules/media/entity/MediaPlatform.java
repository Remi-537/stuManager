package com.kk.stumanager.modules.media.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 媒体平台字典实体（第 48 课）。
 *
 * 【为什么从枚举改成字典表】旧 MediaPlatform 枚举把平台写死在代码里，学院每加一个
 * 发布渠道都要改代码、重新发版；平台/栏目类数据的变化频率由业务决定，属于"配置数据"，
 * 正确形态是字典表 + 后台维护。判断口诀：**会变的数据进表，不变的规则进代码**。
 * 级别（国家级/省级…）暂用字符串存，需要动态化时同样升字典。
 */
@Data
public class MediaPlatform {

    /** 平台 ID */
    private Long id;

    /** 平台名称（唯一键 uk_name，如"外媒""学校网站""微信原创"） */
    private String name;

    /** 排序号，越小越靠前（下拉与列表共用此顺序） */
    private Integer sortOrder;

    /** 状态：1启用 0停用（停用后登记下拉不再出现，历史作品不受影响） */
    private Integer status;

    /** 逻辑删除：0正常 1删除（出库前恒为 0，前端可忽略） */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
