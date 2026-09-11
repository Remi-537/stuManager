package com.kk.stumanager.modules.media.dto;

import lombok.Data;

import java.util.List;

/**
 * 媒体信息分页查询条件
 *
 * 管理列表与"我的媒体信息"共用（my 版本由 Service 填充 userId 内部字段按本人过滤）。
 *
 * 数据权限：collegeId / classIds 由 Service 按当前登录角色自动填充，
 * 前端不传；前端做筛选请用 filterCollegeId / filterClassId。
 */
@Data
public class MediaInfoQuery {

    /** 平台：1微信公众号 2抖音 3B站 4微博 5小红书 6其他；null=全部 */
    private Integer platform;

    /** 状态：0在运营 1已停更 2已注销；null=全部 */
    private Integer status;

    /** 关键字模糊匹配：学生姓名/学号；null=不限 */
    private String keyword;

    // ===== 以下为 Service 内部字段（数据权限 / 本人范围条件） =====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人范围（登录账号ID）
     *
     * @ignore
     */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院数据范围
     *
     * @ignore
     */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：本班数据范围
     *
     * @ignore
     */
    private List<Long> classIds;

    /** 页码，默认 1；小于 1 时按 1 处理 */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100 */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;

    // ===== 前端筛选条件 =====

    /** 学院筛选；null=全部 */
    private Long filterCollegeId;

    /** 班级筛选；null=全部 */
    private Long filterClassId;
}