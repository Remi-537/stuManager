package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

/** 签到/签退结果：告诉学生"分到多少、什么时候到账"。 */
@Data
public class CheckinResultVO {

    /** 活动标题 */
    /** 业务字段：title */
    private String title;
    /** 所选 PU 角色档位名称（如 参赛者） */
    /** 业务字段：roleName */
    private String roleName;
    /** 本次 PU 分值（字符串保留一位小数） */
    /** 业务字段：puScore */
    private String puScore;
    /** 本次操作结果文案（如"已签到"/"已签退"） */
    /** 状态文案 */
    private String statusText;
    /** 到账说明：PU 需主办组织管理员确认发放后才到账 */
    /** 业务字段：puNote */
    private String puNote;
}
