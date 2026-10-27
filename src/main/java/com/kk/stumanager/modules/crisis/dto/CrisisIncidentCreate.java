package com.kk.stumanager.modules.crisis.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事件上报入参
 *
 * 上报即存：DTO 里没有 status 字段，状态由 Service 固定写为「待处置」。
 */
@Data
public class CrisisIncidentCreate {

    /** 事件类型（必填）：1人身安全 2心理危机 3舆情 4公共卫生 5其他 */
    /** 业务字段：incidentType */
    @NotNull(message = "事件类型不能为空")
    @Min(value = 1, message = "事件类型不合法")
    @Max(value = 5, message = "事件类型不合法")
    private Integer incidentType;

    /** 事件等级（必填）：1一般 2较大 3重大 4特别重大；等级 ≥3 时即时通知书记/管理员 */
    /** 业务字段：incidentLevel */
    @NotNull(message = "事件等级不能为空")
    @Min(value = 1, message = "事件等级不合法")
    @Max(value = 4, message = "事件等级不合法")   // 整改 M-13：1一般/2较大/3重大/4特别重大
    private Integer incidentLevel;

    /** 事件标题（必填，最长 100 个字符） */
    /** 业务字段：title */
    @NotBlank(message = "事件标题不能为空")
    @Size(max = 100, message = "事件标题最长 100 个字符")
    private String title;

    /** 发生时间（必填，格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：occurTime */
    @NotNull(message = "发生时间不能为空")
    private LocalDateTime occurTime;

    /** 发生地点（可空，最长 200 个字符） */
    /** 业务字段：location */
    @Size(max = 200, message = "发生地点最长 200 个字符")
    private String location;

    /** 事件描述（必填，最长 2000 个字符） */
    /** 业务字段：description */
    @NotBlank(message = "事件描述不能为空")
    @Size(max = 2000, message = "事件描述最长 2000 个字符")
    private String description;

    /** 涉及学生档案ID列表（必填，英文逗号分隔，最长 500 个字符；至少 1 人，用于绑定事件所属学院） */
    /** 业务字段：involveStudentIds */
    @NotBlank(message = "请至少选择一名涉及学生")
    @Size(max = 500, message = "涉及学生列表最长 500 个字符")
    private String involveStudentIds;

    /**
     * 附件列表（可空，最多 10 个）：元素为 /file/upload 返回的 name/url/size。
     * 文件本体不经过本接口，这里只保存展示与下载元数据。
     */
    @Size(max = 10, message = "最多上传 10 个附件")
    private List<CrisisAttachmentInput> attachments;
}
