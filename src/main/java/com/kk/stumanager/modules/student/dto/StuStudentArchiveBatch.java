package com.kk.stumanager.modules.student.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 整班批量归档入参
 *
 * 前端先调用待归档名单接口展示给学生核对，再把勾选的档案 ID 提交归档；
 * 服务端会逐条复核“同班 + 毕业 + 未归档”，任何一条不符合则整批失败。
 */
@Data
public class StuStudentArchiveBatch {

    /** 班级 ID（必填） */
    @NotNull(message = "请选择班级")
    private Long classId;

    /** 待归档学生档案 ID（必填，最多 500 条） */
    @NotEmpty(message = "请选择待归档学生")
    @Size(max = 500, message = "单次最多归档 500 名学生")
    private List<Long> studentIds;

    /** 归档原因（必填，≤500 字） */
    @NotBlank(message = "请填写归档原因")
    @Size(max = 500, message = "归档原因不能超过 500 字")
    private String reason;
}
