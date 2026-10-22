package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.time.LocalDate;

/** 公寓场景中的学生基本信息与当前住宿信息。 */
@Data
public class ApartmentStudentDetailVO {
    /** 记录ID */
    private Long id;
    /** 学号 */
    private String studentNo;
    /** 姓名 */
    private String name;
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 性别文案 */
    private String genderText;
    /** 出生日期 */
    private LocalDate birthDate;
    /** 联系电话，响应时脱敏 */
    private String phone;
    /** 籍贯 */
    private String nativePlace;
    /** 入学年份 */
    private String enrollYear;
    /** 状态：0正常、1停用 */
    private Integer status;
    /** 状态文案 */
    private String statusText;
    /** 学院名称 */
    private String collegeName;
    /** 专业名称 */
    private String majorName;
    /** 班级名称 */
    private String className;
    /** 床位ID */
    private Long bedId;
    /** 楼栋ID */
    private Long buildingId;
    /** 楼栋名称 */
    private String buildingName;
    /** 房间号 */
    private String roomNo;
    /** 床号 */
    private String bedNo;
}
