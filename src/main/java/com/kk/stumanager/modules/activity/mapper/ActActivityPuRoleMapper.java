package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.entity.ActActivityPuRole;
import com.kk.stumanager.modules.activity.vo.ActivityPuRoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 活动开放档位数据访问层（第 60 课）。SQL 在 resources/mapper/activity/ActActivityPuRoleMapper.xml。
 *
 * 写入采用「清空 + 批量插入」（同一事务）：配置项语义是覆盖式，
 * 差量合并容易在并发编辑时写出半新半旧的口径，不值得省这一条 DELETE。
 */
@Mapper
public interface ActActivityPuRoleMapper {

    /** 新增一条「活动开放档位」 */
    int insert(ActActivityPuRole row);

    /** 清空某活动的开放档位（覆盖式配置的第一步） */
    int deleteByActivity(@Param("activityId") Long activityId);

    /**
     * 某活动开放的档位（联档位表带名称/默认分，含生效分值）。
     *
     * 只返回启用中的档位：停用档位不该再出现在报名下拉里（历史报名已定格，不受影响）。
     */
    List<ActivityPuRoleVO> findByActivity(@Param("activityId") Long activityId);

    /** 某活动开放的档位 ID 集合（报名时校验「选的角色确实开放」） */
    List<Long> findOpenRoleIds(@Param("activityId") Long activityId);

    /** 某活动开放的档位数（0 = 本活动不按角色分档，走活动兜底单值） */
    int countByActivity(@Param("activityId") Long activityId);

    /** 按档位删除所有活动上的引用（档位被物理删除前调用，避免报名下拉指向不存在的档位） */
    int deleteByActivityIdAndRole(@Param("puRoleId") Long puRoleId);
}
