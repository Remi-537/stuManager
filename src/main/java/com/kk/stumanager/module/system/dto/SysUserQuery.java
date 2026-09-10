package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 系统用户分页查询条件
 *
 * <p>GET 查询参数自动绑定（@ModelAttribute），用于用户分页列表接口。</p>
 *
 * <p>第 7 课知识点：查询条件集合。</p>
 * <ul>
 *   <li>字段均可选：null = 不限制（MyBatis 动态 SQL 里用 &lt;if&gt; 判断拼不拼条件）；</li>
 *   <li>Spring MVC 自动把 ?keyword=xx&amp;userType=2 绑定到本对象字段；</li>
 *   <li>命名规范：XxxQuery 是"查询入参"载体。</li>
 * </ul>
 */
@Data
public class SysUserQuery {

    /** 关键字（可空=不限制）：登录账号 / 真实姓名 / 业务编号(学号、工号)，来自 sys_user.username、real_name、user_no 的 LIKE 模糊匹配 */
    private String keyword;

    /** 用户身份筛选：1教师/管理岗 2学生（可空=全部；对应 sys_user.user_type） */
    private Integer userType;

    /** 状态筛选：0正常 1停用（可空=全部；对应 sys_user.status） */
    private Integer status;

    /** 删除状态筛选：0正常 1已删除（可空；前端回收站视图显式传 1；未传时 Service 兜底为 0，即默认只查未删除用户） */
    private Integer deleted;

    /** 页码（可空，Service 默认 1；取值范围 ≥1，小于 1 时收敛为 1） */
    private Integer pageNum;

    /** 每页条数（可空，Service 默认 10；取值范围 ≥1，小于 1 时收敛为 10，大于 100 时收敛为 100） */
    private Integer pageSize;

    /** 内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize；Mapper 仅在 pageSize != null 时拼 LIMIT #{offset}, #{pageSize}（包装类型：空串绑成 null 不报错） */
    private Long offset;
}