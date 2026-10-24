package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.entity.ActPuRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * PU 角色档位数据访问层（第 60 课）。SQL 在 resources/mapper/activity/ActPuRoleMapper.xml。
 *
 * 档位是全局字典：读多写少，findAll 一次性返回（不做分页）——
 * 档位总量是个位数级别，硬套分页只会让前端多写一层翻页逻辑。
 */
@Mapper
public interface ActPuRoleMapper {

    /** 新增档位（useGeneratedKeys 回填 id） */
    int insert(ActPuRole role);

    /** 编辑档位（名称/默认分/排序/状态/备注；role_code 不允许改） */
    int update(ActPuRole role);

    /** 按主键查（不存在返回 null） */
    ActPuRole findById(@Param("id") Long id);

    /** 按角色编码查全局模板（管理端查重与"按编码定位"用） */
    ActPuRole findByCode(@Param("roleCode") String roleCode);

    /** 更新活动专属身份（名称/默认分/排序；WHERE 带 activity_id，防跨活动误改） */
    int updateScoped(ActPuRole role);

    /**
     * 档位列表（管理端维护页）。
     *
     * @param keyword 角色名称/编码模糊匹配（可空）
     * @param status  状态过滤：0启用 1停用（可空 = 全部）
     */
    List<ActPuRole> findAll(@Param("keyword") String keyword, @Param("status") Integer status);

    /** 该档位下的报名记录数（删除前的引用检查：已有人报名就不许删） */
    int countSignupRefs(@Param("id") Long id);

    /** 物理删除档位（调用方已确认无报名引用；档位是配置而非业务数据，不需要软删） */
    int deleteById(@Param("id") Long id);

    /** 删除某活动的全部专属身份（活动彻底删除时清理，调用前须已删报名） */
    int deleteScopedByActivity(@Param("activityId") Long activityId);
}
