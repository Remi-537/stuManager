package com.kk.stumanager.module.system.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 菜单权限实体：与 sys_menu 表一一对应。
 *
 * <p>第 6 课知识点：
 * 1. 树形结构：parent_id 指向父节点，根节点 parent_id=0；
 * 2. 类型三态：D 目录（无接口）/ C 菜单（页面）/ F 按钮（权限标识）；
 * 3. perms 权限标识规范：模块:实体:动作（system:user:list），@SaCheckPermission 用它比对；
 * 4. 列名映射：menu_type → menuType（靠 map-underscore-to-camel-case 自动完成）。
 *
 * 你的任务：补齐 8 个字段（private 修饰），类型看注释。
 */
@Data
public class SysMenu {

    // TODO: Long id
    private Long id;

    // TODO: Long parentId     —— 父菜单ID，0 表示根节点
    private Long parentId;

    // TODO: String menuName   —— 菜单名称
    private String menuName;

    // TODO: String menuType   —— 类型：D目录 C菜单 F按钮
    private String menuType;

    // TODO: String path       —— 前端路由路径（可为 null）
    private String path;

    // TODO: String perms      —— 权限标识（如 system:user:list，F 按钮才有值）
    private String perms;

    // TODO: Integer sort      —— 显示排序
    private Integer sort;

    // 树形结构：子菜单集合（不是数据库字段！SQL 不查它，只用于树组装，加 @JsonInclude 或直接忽略）
    // TODO: List<SysMenu> children    —— 注意 import java.util.List；getter/setter 由 @Data 生成
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<SysMenu> children = new ArrayList<>();

    // TODO: LocalDateTime createTime —— 创建时间
    private LocalDateTime createTime;
}