package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 晚归记录（Web 管理端列表）。 */
@Data
public class LateReturnRecordVO {
    /** 记录 ID */
    private Long id;
    /** 学号 */
    private String studentNo;
    /** 姓名 */
    private String studentName;
    /** 学院名称 */
    private String collegeName;
    /** 班级名称 */
    private String className;
    /** 宿舍楼 */
    private String buildingName;
    /** 房间号 */
    private String roomNo;
    /** 床号 */
    private String bedNo;
    /** 宿舍展示文本 */
    private String dormText;
    /** 晚归时间 */
    private LocalDateTime lateTime;
    /** 晚归原因 */
    private String reason;
    /** 提交 IP */
    private String submitIp;
    /** 登记时间 */
    private LocalDateTime createTime;
    /** 附件 */
    private List<LateReturnAttachmentVO> attachments;
}
