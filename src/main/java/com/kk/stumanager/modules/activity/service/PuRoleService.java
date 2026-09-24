package com.kk.stumanager.modules.activity.service;

import com.kk.stumanager.modules.activity.dto.PuRoleAssign;
import com.kk.stumanager.modules.activity.dto.PuRoleCreate;
import com.kk.stumanager.modules.activity.vo.ActivityPuRoleVO;
import com.kk.stumanager.modules.activity.vo.PuRoleVO;

import java.util.List;

/**
 * PU 角色档位服务（第 60 课）。
 *
 * 两个层次别混：
 *   ① **全局档位**（act_pu_role）：管理员统一配置"观众 0.5 / 参赛者 1.0 / 组织者 2.0"，
 *      全站复用，属于系统级字典——所以维护入口在系统管理，权限是 activity:pu:role；
 *   ② **活动开放档位**（act_activity_pu_role）：发布者决定"本活动开放哪几档、各自多少分"，
 *      属于业务动作——权限是 activity:manage，并且要过"限本组织/本院"的数据范围闸。
 */
public interface PuRoleService {

    /**
     * 档位列表（管理端维护页）。
     *
     * @param keyword 角色名称/编码模糊匹配（可空）
     * @param status  状态过滤：0启用 1停用（可空 = 全部）
     */
    List<PuRoleVO> list(String keyword, Integer status);

    /** 启用中的档位（报名选角色用；任何登录用户可读，否则学生看不到可选身份） */
    List<PuRoleVO> listEnabled();

    /** 新增档位（角色编码唯一；分值须 0.5 步进、0~20） */
    Long create(PuRoleCreate dto);

    /** 编辑档位（编码不可改；分值步进/范围同样校验） */
    void update(Long id, PuRoleCreate dto);

    /**
     * 删除档位。
     *
     * <p>已被报名选过的档位**不允许删**（历史报名的角色名会变空）——请改用"停用"：
     * 停用后不再出现在报名下拉里，历史报名不受影响。
     */
    void delete(Long id);

    /** 某活动开放的档位（含生效分值；登录可读，学生报名弹窗要用） */
    List<ActivityPuRoleVO> activityRoles(Long activityId);

    /**
     * 覆盖式配置某活动开放的档位（发布者/管理岗；需过活动管理闸）。
     *
     * <p>只允许在**草稿 / 报名中**阶段改：活动开始后再改档位，等于事后改规则，
     * 会与"已产生的待发放分值"打架。已产生的流水按签到时的快照走，不回改。
     */
    void assignActivityRoles(Long activityId, PuRoleAssign dto);
}
