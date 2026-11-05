package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 单条学生归档入参
 *
 * 仅接收归档原因；操作人/时间由服务端按登录态与当前时间生成。
 */
@Data
public class StuStudentArchiveCreate {

    /** 归档原因（必填，≤500 字） */
    @NotBlank(message = "请填写归档原因")
    @Size(max = 500, message = "归档原因不能超过 500 字")
    private String reason;
}
