package com.kk.stumanager.module.student.vo;

import com.kk.stumanager.module.student.entity.StuStudent;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 学生档案响应模型
 *
 * <p>学生档案出参 VO。username/userNo（账号信息）与 className/collegeName/majorName（班级链信息）
 * 都不在实体里，由 StuStudentMapper.xml 的五表 LEFT JOIN 一次带出——「Entity 不出网、VO 按需组装」的典型落地。</p>
 *
 * <p>数据来源：StuStudentMapper.xml 的 findByQuery / findById（stu_student LEFT JOIN sys_user、
 * edu_class、edu_college、edu_major）；身份证号由 StuStudentServiceImpl.maskIdCard 统一脱敏。</p>
 */
@Data
public class StuStudentVO {

    /** 学生档案主键 ID（来自 stu_student.id，不会为 null） */
    private Long id;
    /** 登录账号 ID（→sys_user.id，一学生一账号；来自 stu_student.user_id，不会为 null） */
    private Long userId;

    /** 登录账号（JOIN sys_user.username 带出；联表查询填充，未关联时为 null） */
    private String username;

    /** 学号（JOIN sys_user.user_no 带出，学号唯一主权在 sys_user.user_no；联表查询填充，未关联时为 null） */
    private String userNo;

    /** 姓名（来自 stu_student.name，不会为 null） */
    private String name;
    /** 性别：0未知 1男 2女（来自 stu_student.gender，不会为 null，DB 默认 0） */
    private Integer gender;
    /** 出生日期：格式 yyyy-MM-dd（LocalDate，序列化为 ISO-8601）；来自 stu_student.birth_date，可为 null（未填写） */
    private LocalDate birthDate;

    /** 身份证号：已脱敏——保留前 4 位与后 4 位，中间 8 位以 ******** 替代（common/utils/MaskUtils.maskIdCard）；
     *  来自 stu_student.id_card，可为 null（未填写），原值长度小于 8 时原样返回不脱敏 */
    private String idCard;

    /** 联系电话：已脱敏——保留前 3 位与后 4 位，中间 4 位以 **** 替代（MaskUtils.maskPhone）；
     *  来自 stu_student.phone，可为 null；长度不足 7 位整体打码为 ***。
     *  注意：花名册导出（StuStudentExport.phone）保留明文，导出是授权下载、需要能直接联系学生 */
    private String phone;
    /** 籍贯（来自 stu_student.native_place，可为 null） */
    private String nativePlace;
    /** 所在班级 ID（→edu_class.id；来自 stu_student.class_id，可为 null——NULL 表示未分班） */
    private Long classId;

    /** 班级名称（联表查询填充：LEFT JOIN edu_class ON edu_class.id = stu_student.class_id；未关联时为 null） */
    private String className;

    /** 所属学院 ID（→edu_college.id，取自所关联班级的 edu_class.college_id；联表查询填充，未分班时为 null） */
    private Long collegeId;

    /** 学院名称（联表查询填充：LEFT JOIN edu_college ON edu_college.id = edu_class.college_id；未关联时为 null） */
    private String collegeName;

    /** 所属专业 ID（→edu_major.id，取自所关联班级的 edu_class.major_id；联表查询填充，未分班时为 null） */
    private Long majorId;

    /** 专业名称（联表查询填充：LEFT JOIN edu_major ON edu_major.id = edu_class.major_id；未关联时为 null） */
    private String majorName;

    /** 入学年份：字符串格式 yyyy，如 2024（VARCHAR(10)）；来自 stu_student.enroll_year，可为 null（未填写） */
    private String enrollYear;
    /** 学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍（来自 stu_student.status，不会为 null，DB 默认 0） */
    private Integer status;
    /** 宿舍楼（来自 stu_student.dorm_building，可为 null） */
    private String dormBuilding;
    /** 宿舍号（来自 stu_student.dorm_room，可为 null） */
    private String dormRoom;
    /** 创建时间：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；来自 stu_student.create_time，不会为 null */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（基础字段拷贝；联表字段由 XML 查询时直接映射到同名属性） */
    public static StuStudentVO from(StuStudent student) {
        StuStudentVO vo = new StuStudentVO();
        BeanUtils.copyProperties(student, vo);
        return vo;
    }
}
