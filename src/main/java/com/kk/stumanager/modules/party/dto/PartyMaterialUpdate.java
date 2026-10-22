package com.kk.stumanager.modules.party.dto;

import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 发展材料编辑入参
 *
 * 图片与标题均可选（至少传一项，由 Service 校验）；
 * 学生仅可改本人「当前阶段」且未审核通过的材料；教师可改本院任意材料（历史纠正）。
 */
@Data
public class PartyMaterialUpdate {

    /** 新图片地址（可空；必须是系统上传接口返回的图片地址；最长 500 个字符） */
    /** 业务字段：imageUrl */
    @Size(max = 500, message = "图片地址最长 500 个字符")
    private String imageUrl;

    /** 新材料标题（可空；最长 100 个字符） */
    /** 业务字段：title */
    @Size(max = 100, message = "材料标题最长 100 个字符")
    private String title;
}
