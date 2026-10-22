package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 学生导入的「行模型」：Excel 的一行 ↔ 本类的一个对象。
 *
 * EasyExcel 读文件时，按 @ExcelProperty 的 index 把每一列的值塞进对应字段，
 * 然后把这个对象交给监听器（StuStudentImportListener）——你不需要写任何"解析单元格"的代码。
 *
 * @ExcelProperty(value = "学号", index = 0) 两个属性的分工：
 *   value = 写方向（生成模板/导出）时的表头名；index = 读方向绑定的列序号（从 0 开始数）。
 *
 * 性别列是 String 而不是 Integer：兼容 "男/女" 中文和 "0/1/2" 数字，
 * 翻译成编码的动作放在监听器里——行模型只负责搬运，不负责理解。
 *
 * 非 API 模型：EasyExcel 的行模型（Excel 读写用），不是接口的请求/响应模型，不进入 Apifox 数据模型。
 *
 * @ignore
 */
@Data
public class StuStudentImport {

    /** 学号：必填 */
    @ExcelProperty(value = "学号", index = 0)
    private String studentNo;

    /** 姓名：必填 */
    @ExcelProperty(value = "姓名", index = 1)
    private String name;

    /** 性别：支持 男/女/0/1/2，可空 */
    @ExcelProperty(value = "性别", index = 2)
    private String gender;

    /** 班级编码：必填，如 SE2401 */
    @ExcelProperty(value = "班级编码", index = 3)
    private String classCode;

    /** 入学年份，如 2024 */
    @ExcelProperty(value = "入学年份", index = 4)
    private String enrollYear;

    /** 联系电话 */
    @ExcelProperty(value = "联系电话", index = 5)
    private String phone;

    /** 身份证号：可空，最长 18 位 */
    @ExcelProperty(value = "身份证号", index = 6)
    private String idCard;

    /** 生源地：可空，如 山东济南 */
    @ExcelProperty(value = "生源地", index = 7)
    private String nativePlace;

    /** 宿舍楼：可空 */
    @ExcelProperty(value = "宿舍楼", index = 8)
    private String dormBuilding;

    /** 宿舍号：可空 */
    @ExcelProperty(value = "宿舍号", index = 9)
    private String dormRoom;

    /** 学籍状态：在读/休学/退学/毕业/入伍保留学籍；可空，默认在读 */
    @ExcelProperty(value = "学籍状态", index = 10)
    private String statusText;

    /**
     * 学院编码：建议填写，与班级编码配合做三级一致性校验。
     *
     * <p>放在末尾而不是插在班级编码后，是为了兼容旧模板：旧文件的列顺序不变，
     * 新模板只是多了两列；旧模板导入时这两列为空，仍按班级编码解析。</p>
     */
    @ExcelProperty(value = "学院编码", index = 11)
    private String collegeCode;

    /** 专业编码：建议填写，与学院/班级编码配合校验。 */
    @ExcelProperty(value = "专业编码", index = 12)
    private String majorCode;
}
