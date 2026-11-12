package com.kk.stumanager.modules.apartment.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 学生晚归登记记录（学生信息按提交时刻快照保存）。 */
@Data
public class AptLateReturn {
    /** 记录 ID */
    private Long id;
    /** 学生档案 ID（学生被硬删时置空） */
    private Long studentId;
    /** 学号快照 */
    private String studentNo;
    /** 姓名快照 */
    private String studentName;
    /** 学院名称快照 */
    private String collegeName;
    /** 班级名称快照 */
    private String className;
    /** 宿舍楼快照 */
    private String buildingName;
    /** 房间号快照 */
    private String roomNo;
    /** 床号快照 */
    private String bedNo;
    /** 宿舍展示文本（如 C3B-205-2号床） */
    private String dormText;
    /** 晚归时间 */
    private LocalDateTime lateTime;
    /** 晚归原因 */
    private String reason;
    /** 附件 JSON：[{name,url,size}] */
    private String attachmentJson;
    /** 提交 IP */
    private String submitIp;
    /** 登记时间 */
    private LocalDateTime createTime;
}
