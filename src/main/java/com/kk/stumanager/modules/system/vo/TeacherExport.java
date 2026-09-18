package com.kk.stumanager.modules.system.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 教师导出行模型
 *
 * 非 API 模型：EasyExcel 写「教师花名册.xlsx」的行模型，不进入 Apifox 数据模型。
 * 手机号是**明文**（与学生花名册同一口径：导出文件供线下办公用，接口出参仍脱敏），
 * 因此导出端点单独收口在 system:teacher:export 权限点上。
 *
 * @ignore
 */
@Data
public class TeacherExport {

    @ExcelProperty(value = "工号", index = 0)
    private String userNo;

    @ExcelProperty(value = "登录账号", index = 1)
    private String username;

    @ExcelProperty(value = "姓名", index = 2)
    private String realName;

    @ExcelProperty(value = "角色", index = 3)
    private String roleText;

    @ExcelProperty(value = "所属学院", index = 4)
    private String collegeName;

    @ExcelProperty(value = "联系电话", index = 5)
    private String phone;

    @ExcelProperty(value = "邮箱", index = 6)
    private String email;

    @ExcelProperty(value = "状态", index = 7)
    private String statusText;

    @ExcelProperty(value = "创建时间", index = 8)
    private String createTime;
}