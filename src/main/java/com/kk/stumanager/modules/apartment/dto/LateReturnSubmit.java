package com.kk.stumanager.modules.apartment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 小程序晚归登记提交入参。 */
@Data
public class LateReturnSubmit {
    /** 学号（服务端据此重新读取学生信息，不信任客户端回填） */
    @NotBlank(message = "学号不能为空")
    @Size(max = 30, message = "学号不能超过 30 个字符")
    private String studentNo;

    /** 学生填写的姓名，服务端与学号对应真实姓名校验 */
    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String name;

    /** 晚归时间；不传则取服务器当前时间 */
    private LocalDateTime lateTime;

    /** 晚归原因 */
    @NotBlank(message = "请填写晚归原因")
    @Size(max = 500, message = "晚归原因不能超过 500 个字符")
    private String reason;

    /** 附件（图片/文件），非必填 */
    @Valid
    @Size(max = 6, message = "附件最多 6 个")
    private List<LateReturnAttachmentInput> attachments;
}
