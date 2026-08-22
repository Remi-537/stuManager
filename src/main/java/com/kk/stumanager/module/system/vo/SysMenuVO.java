package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysMenu;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 菜单出参 VO（树形结构，children 递归转换）。
 * 修正：Entity 永不出网——树也要走 VO。
 */
@Data
public class SysMenuVO {

    private Long id;
    private Long parentId;
    private String menuName;
    private String menuType;
    private String path;
    private String perms;
    private Integer sort;
    private LocalDateTime createTime;

    /** 子菜单（递归：每个子节点同样转 VO） */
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
