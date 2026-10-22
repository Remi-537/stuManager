package com.kk.stumanager.modules.system.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 教师导入行模型：Excel 一行对应一个对象
 *
 * 学院、班级均填【编码】（如 CS / SE2401）；班级可空，填写后该班级的辅导员绑定为这位教师。
 * 角色填中文（辅导员/院长/学工书记），服务端也兼容直接填 role_code（counselor/dean/secretary）。
 *
 * 非 API 模型：EasyExcel 的行模型（Excel 读写用），不是接口的请求/响应模型，不进入 Apifox 数据模型。
 *
 * @ignore
 */
@Data
public class TeacherImport {

    @ExcelProperty(value = "工号", index = 0)
    private String userNo;

    @ExcelProperty(value = "姓名", index = 1)
    private String realName;

    @ExcelProperty(value = "角色", index = 2)
    private String roleText;

    @ExcelProperty(value = "学院编码", index = 3)
    private String collegeCode;

    @ExcelProperty(value = "联系电话", index = 4)
    private String phone;

    @ExcelProperty(value = "邮箱", index = 5)
    private String email;

    @ExcelProperty(value = "状态", index = 6)
    private String statusText;

    /** 班级编码（可空）：填写后把该班级的辅导员设为这位教师；留空则不设置 */
    @ExcelProperty(value = "班级编码", index = 7)
    private String classCode;
}