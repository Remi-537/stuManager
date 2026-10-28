package com.kk.stumanager.modules.enlist.dto;

import lombok.Data;

/**
 * 信息采集表导入行模型（第 81 课，与「信息采集表」Sheet 布局对应）。
 *
 * 两级表头：第 1 行为 父亲信息/母亲信息/家庭优待金发至父母，
 * 第 2 行为各子列（姓名/身份证/联系电话、称谓/姓名），由 Service 按位置解析。
 * 按公民身份证号匹配学生，缺身份证号时按姓名兜底（重名行报错）。
 *
 * @ignore
 */
@Data
public class EnlistFamilyImport {

    /** 姓名 */
    private String name;

    /** 公民身份证号 */
    private String idCard;

    /** 父亲姓名 */
    private String fatherName;

    /** 父亲身份证号 */
    private String fatherIdCard;

    /** 父亲联系电话 */
    private String fatherPhone;

    /** 母亲姓名 */
    private String motherName;

    /** 母亲身份证号 */
    private String motherIdCard;

    /** 母亲联系电话 */
    private String motherPhone;

    /** 家庭优待金领取人称谓 */
    private String preferentialTitle;

    /** 家庭优待金领取人姓名 */
    private String preferentialName;
}
