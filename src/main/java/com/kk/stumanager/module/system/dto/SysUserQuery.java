package com.kk.stumanager.module.system.dto;

import lombok.Data;

/**
 * 用户列表查询条件（GET 查询参数自动绑定）。
 *
 * <p>第 7 课知识点：查询条件集合。
 * <ul>
 *   <li>字段均可选：null = 不限制（MyBatis 动态 SQL 里用 &lt;if&gt; 判断拼不拼条件）；</li>
 *   <li>Spring MVC 自动把 ?keyword=xx&amp;userType=2 绑定到本对象字段；</li>
 *   <li>命名规范：XxxQuery 是"查询入参"载体。</li>
 * </ul>
 */
@Data
public class SysUserQuery {

    /** 关键字：登录账号 / 姓名（模糊匹配，可空） */
    private String keyword;

    /** 用户类型：1教师/管理岗 2学生（可空=全部） */
    private Integer userType;

    /** 状态：0正常 1停用（可空=全部） */
    private Integer status;

    /** 删除状态：0正常 1已删除（可空=全部） */
    private Integer deleted;

    /** 页码（从 1 开始） */
    private Integer pageNum;

    /** 每页条数 */
    private Integer pageSize;

    /** 内部计算字段：LIMIT 偏移量 = (pageNum-1)*pageSize，Service 填充，前端无需传 */
    /** 内部计算字段：LIMIT 偏移量 = (pageNum-1)*pageSize，Service 填充（包装类型：空串绑成 null 不报错） */
    private Long offset;
}
