package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysUser;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户出参 VO（脱敏，不含密码）。
 */
@Data
public class SysUserVO {

    private Long id;
    private String username;
    private String realName;

    /** 用户身份：1教师/管理岗 2学生 */
    private Integer userType;

    /** 业务编号：学生=学号，教师=工号 */
    private String userNo;

    /** 归属学院ID（教师的数据范围依赖此字段；前端用学院下拉回显名称） */
    private Long collegeId;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    private Integer status;

    /** 逻辑删除：0正常 1已删除（整改 #8：前端回收站视图与按钮显隐依赖此字段） */
    private Integer deleted;

    private LocalDateTime createTime;

    /** 角色编码集合（列表/登录/当前用户接口都会填充） */
    private List<String> roles;

    /** 权限标识集合（登录/当前用户接口填充，前端按钮级显隐用） */
    private List<String> perms;

    public static SysUserVO from(SysUser user) {
        SysUserVO vo = new SysUserVO();
        BeanUtils.copyProperties(user, vo);
        return vo;
    }
}
