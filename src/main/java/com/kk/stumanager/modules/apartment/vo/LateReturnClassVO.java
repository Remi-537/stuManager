package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 小程序晚归登记的班级下拉项（只列出有在读学生的班级）。 */
@Data
public class LateReturnClassVO {
    /** 班级 ID */
    private Long id;
    /** 班级名称 */
    private String className;
    /** 学院名称 */
    private String collegeName;
}
