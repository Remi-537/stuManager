package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.modules.system.entity.SysMenu;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统菜单响应模型
 *
 * 系统维护模块菜单出参 VO：树形结构，children 递归转换；修正：Entity 永不出网——树也要走 VO。
 */
@Data
public class SysMenuVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 父菜单 ID（0 表示根节点） */
    /** 业务字段：parentId */
    private Long parentId;
    /** 菜单名称（如 系统管理 / 用户新增） */
    /** 业务字段：menuName */
    private String menuName;
    /** 菜单类型：D目录 / C菜单 / F按钮（前端渲染标签与权限粒度判断用） */
    /** 业务字段：menuType */
    private String menuType;
    /** 前端路由路径（如 /system/user；F 按钮为 null） */
    /** 业务字段：path */
    private String path;
    /** 权限标识（如 system:user:list；F 按钮为空，前端按钮级显隐与后端鉴权用） */
    /** 业务字段：perms */
    private String perms;
    /** 显示排序（同层按此升序） */
    /** 显示顺序 */
    private Integer sort;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 子菜单（树形递归转换；叶子节点为空数组 []） */
    /** 业务字段：children */
    private List<SysMenuVO> children;

    public static SysMenuVO from(SysMenu menu) {
        SysMenuVO vo = new SysMenuVO();
        BeanUtils.copyProperties(menu, vo);
        if (menu.getChildren() != null) {
            vo.setChildren(menu.getChildren().stream().map(SysMenuVO::from).toList());
        }
        return vo;
    }
}
