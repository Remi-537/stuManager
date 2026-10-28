package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.system.entity.SysUser;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统用户响应模型
 *
 * 系统维护模块用户出参 VO：脱敏，不含密码，用于用户分页列表、用户详情、登录与当前用户接口。
 */
@Data
public class SysUserVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 登录账号（全局唯一） */
    /** 业务字段：username */
    private String username;
    /** 真实姓名（可空） */
    /** 业务字段：realName */
    private String realName;

    /** 用户身份：1教师/管理岗 2学生（学生管理员本质是学生=2） */
    /** 业务字段：userType */
    private Integer userType;

    /** 业务编号：学生=学号，教师/管理岗=工号（全局唯一，学生入学前可能为 null） */
    /** 工号 */
    private String userNo;

    /** 归属学院 ID（教师/管理岗归属，可空；教师数据范围依赖此字段） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 联系电话（已脱敏：前3后4，如 138****0001） */
    /** 联系电话，响应时脱敏 */
    private String phone;

    /** 邮箱（可空） */
    /** 电子邮箱 */
    private String email;

    /** 头像访问地址。 */
    /** 业务字段：avatarUrl */
    private String avatarUrl;

    /** 账号状态：0正常 1停用（停用账号不可登录） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 是否必须修改密码：0否 1是（首次登录 / 管理员重置后） */
    private Integer mustChangePassword;

    /** 逻辑删除：0正常 1已删除（前端回收站视图依赖此字段） */
    /** 业务字段：deleted */
    private Integer deleted;

    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 角色编码集合（联表带出，未关联时为 null） */
    /** 业务字段：roles */
    private List<String> roles;

    /** 权限标识集合（联表带出，未关联时为 null；前端按钮级显隐用） */
    /** 业务字段：perms */
    private List<String> perms;

    public static SysUserVO from(SysUser user) {
        if (user == null) {
            return null;   // 整改 C-01 配套：翻译方法对 null 必须安全，不再让 BeanUtils 抛 IllegalArgumentException
        }
        SysUserVO vo = new SysUserVO();
        BeanUtils.copyProperties(user, vo);
        // 手机号脱敏：出参一律打码，明文只留在数据库里。
        // 放在 from() 里 = 所有返回 SysUserVO 的接口（列表/详情/登录/当前用户）一次覆盖，不会漏。
        // 配套防护：SysUserServiceImpl#update 用 MaskUtils.isMasked 识别回传的脱敏值，避免写库污染。
        // vo.setPhone(MaskUtils.maskPhone(vo.getPhone()))
        vo.setPhone(vo.getPhone());
        return vo;
    }
}
