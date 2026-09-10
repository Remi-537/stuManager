package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysMenu;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统菜单响应模型
 *
 * <p>系统维护模块菜单出参 VO：树形结构，children 递归转换；修正：Entity 永不出网——树也要走 VO。</p>
 */
@Data
public class SysMenuVO {

    /** 主键 ID（来自 sys_menu.id，不会为 null） */
    private Long id;
    /** 父菜单 ID（来自 sys_menu.parent_id，0 表示根节点，不会为 null） */
    private Long parentId;
    /** 菜单名称（来自 sys_menu.menu_name，不会为 null）：如 系统管理 / 用户新增 */
    private String menuName;
    /** 菜单类型：D目录 / C菜单 / F按钮（来自 sys_menu.menu_type，不会为 null；前端渲染标签与权限粒度判断用） */
    private String menuType;
    /** 前端路由路径（来自 sys_menu.path，如 /system/user；D 目录与 C 菜单有值，F 按钮为 null） */
    private String path;
    /** 权限标识（来自 sys_menu.perms，如 system:user:list，@SaCheckPermission 用它比对；D 目录为 null、C 菜单均有值，数据库列允许为 null） */
    private String perms;
    /** 显示排序（来自 sys_menu.sort，不会为 null；同层按此升序） */
    private Integer sort;
    /** 创建时间（来自 sys_menu.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601） */
    private LocalDateTime createTime;

    /** 子菜单（Service 拼树时挂载并递归转 VO；叶子节点为空数组 []，不会为 null） */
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
