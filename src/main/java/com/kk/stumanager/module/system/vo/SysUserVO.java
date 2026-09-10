package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.module.system.entity.SysUser;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统用户响应模型
 *
 * <p>系统维护模块用户出参 VO：脱敏，不含密码，用于用户分页列表、用户详情、登录与当前用户接口。</p>
 */
@Data
public class SysUserVO {

    /** 主键 ID（来自 sys_user.id，不会为 null） */
    private Long id;
    /** 登录账号（来自 sys_user.username，全局唯一，不会为 null） */
    private String username;
    /** 真实姓名（来自 sys_user.real_name，数据库允许为 null） */
    private String realName;

    /** 用户身份：1教师/管理岗 2学生（来自 sys_user.user_type，不会为 null；学生管理员本质是学生=2） */
    private Integer userType;

    /** 业务编号：学生=学号，教师/管理岗=工号（来自 sys_user.user_no，全局唯一，学生入学前可能为 null） */
    private String userNo;

    /** 归属学院 ID（来自 sys_user.college_id，指向 edu_college.id；教师/管理岗归属，可为 null；教师的数据范围依赖此字段，前端用学院下拉回显名称） */
    private Long collegeId;

    /** 联系电话（来自 sys_user.phone，可为 null；**已脱敏**：保留前 3 后 4，如 138****0001。写入时脱敏值会被忽略以保持原值） */
    private String phone;

    /** 邮箱（来自 sys_user.email，可为 null） */
    private String email;

    /** 账号状态：0正常 1停用（来自 sys_user.status，不会为 null；停用账号不可登录） */
    private Integer status;

    /** 逻辑删除：0正常 1已删除（来自 sys_user.deleted，不会为 null；整改 #8：前端回收站视图与按钮显隐依赖此字段） */
    private Integer deleted;

    /** 创建时间（来自 sys_user.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601，如 2026-09-09T01:04:00） */
    private LocalDateTime createTime;

    /** 角色编码集合（联表 sys_role.role_code 查询填充：用户列表/详情、登录、当前用户接口会填充；用户下拉选项接口不填充，此时为 null） */
    private List<String> roles;

    /** 权限标识集合（联表聚合 sys_menu.perms 填充：登录/当前用户接口填充，其余接口为 null；前端按钮级显隐用） */
    private List<String> perms;

    public static SysUserVO from(SysUser user) {
        SysUserVO vo = new SysUserVO();
        BeanUtils.copyProperties(user, vo);
        // 手机号脱敏（第 31 课整改 3）：出参一律打码，明文只留在数据库里。
        // 放在 from() 里 = 所有返回 SysUserVO 的接口（列表/详情/登录/当前用户）一次覆盖，不会漏。
        // 配套防护：SysUserServiceImpl#update 用 MaskUtils.isMasked 识别回传的脱敏值，避免写库污染。
        vo.setPhone(MaskUtils.maskPhone(vo.getPhone()));
        return vo;
    }
}
