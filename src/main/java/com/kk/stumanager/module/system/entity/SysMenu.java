package com.kk.stumanager.module.system.entity;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 菜单权限实体：与 sys_menu 表一一对应。
 *
 * <p>树形结构：parent_id 指向父节点，根节点 parent_id=0；
 * 类型三态：D 目录 / C 菜单 / F 按钮；perms 权限标识（模块:实体:动作）。</p>
 */
@Data
public class SysMenu {

    /** 主键 ID（自增） */
    private Long id;

    /** 父菜单 ID：0 表示根节点（树组装时判断"是不是根"的依据） */
    private Long parentId;

    /** 菜单名称：如 系统管理 / 用户新增 */
    private String menuName;

    /** 菜单类型：D 目录 / C 菜单 / F 按钮（前端渲染与权限判断用） */
    private String menuType;

    /** 前端路由路径：如 /system/user（只有 C 菜单有，F 按钮为 null） */
    private String path;

    /** 权限标识：如 system:user:list（@SaCheckPermission 用它做比对） */
    private String perms;

    /** 显示排序：同层菜单按此升序排列 */
    private Integer sort;

    /** 树形子菜单：非数据库列！SQL 不查它，只在 Service 拼树时填充（初始化空列表防 NPE） */
    private List<SysMenu> children = new ArrayList<>();

    /** 创建时间 */
    private LocalDateTime createTime;
}
