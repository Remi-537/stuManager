package com.kk.stumanager.modules.activity.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.activity.dto.PuRoleAssign;
import com.kk.stumanager.modules.activity.dto.PuRoleCreate;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.entity.ActActivityPuRole;
import com.kk.stumanager.modules.activity.entity.ActActivityStatus;
import com.kk.stumanager.modules.activity.entity.ActPuRole;
import com.kk.stumanager.modules.activity.entity.PuScoreRule;
import com.kk.stumanager.modules.activity.mapper.ActActivityPuRoleMapper;
import com.kk.stumanager.modules.activity.mapper.ActPuRoleMapper;
import com.kk.stumanager.modules.activity.service.ActivityAccessGuard;
import com.kk.stumanager.modules.activity.service.PuRoleService;
import com.kk.stumanager.modules.activity.vo.ActivityPuRoleVO;
import com.kk.stumanager.modules.activity.vo.PuRoleVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * PU 角色档位实现（第 60 课）。
 *
 * 【分值口径，全项目统一】0.5 步进、0~20、0 = 不计分——
 * 与请假"0.5 天步进"是同一套习惯，学生和老师都不用重新理解一套规则。
 * 步进校验必须在 Service 做：@DecimalMin/@DecimalMax 只能管边界，管不了"是不是 0.5 的倍数"。
 */
@Slf4j
@Service
public class PuRoleServiceImpl implements PuRoleService {

    /** 启用 */
    private static final int STATUS_ENABLED = 0;

    /** 停用 */
    private static final int STATUS_DISABLED = 1;

    private final ActPuRoleMapper puRoleMapper;
    private final ActActivityPuRoleMapper activityPuRoleMapper;
    private final ActivityAccessGuard accessGuard;

    public PuRoleServiceImpl(ActPuRoleMapper puRoleMapper,
                             ActActivityPuRoleMapper activityPuRoleMapper,
                             ActivityAccessGuard accessGuard) {
        this.puRoleMapper = puRoleMapper;
        this.activityPuRoleMapper = activityPuRoleMapper;
        this.accessGuard = accessGuard;
    }

    @Override
    public List<PuRoleVO> list(String keyword, Integer status) {
        return puRoleMapper.findAll(keyword, status).stream().map(this::toVO).toList();
    }

    @Override
    public List<PuRoleVO> listEnabled() {
        return puRoleMapper.findAll(null, STATUS_ENABLED).stream().map(this::toVO).toList();
    }

    @Override
    @Transactional
    public Long create(PuRoleCreate dto) {
        BigDecimal score = requireValidScore(dto.getDefaultPu(), "默认 PU 分值");
        if (puRoleMapper.findByCode(dto.getRoleCode()) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "角色编码已存在: " + dto.getRoleCode());
        }
        ActPuRole role = new ActPuRole();
        role.setRoleCode(dto.getRoleCode());
        role.setRoleName(dto.getRoleName().trim());
        role.setDefaultPu(score);
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(normalizeStatus(dto.getStatus()));
        role.setRemark(dto.getRemark());
        puRoleMapper.insert(role);
        return role.getId();
    }

    @Override
    @Transactional
    public void update(Long id, PuRoleCreate dto) {
        ActPuRole exists = puRoleMapper.findById(id);
        if (exists == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "PU 档位不存在: id=" + id);
        }
        BigDecimal score = requireValidScore(dto.getDefaultPu(), "默认 PU 分值");
        // 编码是入库口径：改了会让"日志里的 audience"和"库里的 player"对不上，所以只提示不改
        if (StringUtils.hasText(dto.getRoleCode()) && !dto.getRoleCode().equals(exists.getRoleCode())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "角色编码不可修改，如需调整请新建档位并停用旧的");
        }
        ActPuRole upd = new ActPuRole();
        upd.setId(id);
        upd.setRoleName(dto.getRoleName().trim());
        upd.setDefaultPu(score);
        upd.setSort(dto.getSort() == null ? exists.getSort() : dto.getSort());
        upd.setStatus(dto.getStatus() == null ? exists.getStatus() : normalizeStatus(dto.getStatus()));
        upd.setRemark(dto.getRemark());
        puRoleMapper.update(upd);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        ActPuRole exists = puRoleMapper.findById(id);
        if (exists == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "PU 档位不存在: id=" + id);
        }
        // 引用检查：已被报名选过就只允许停用（停用后不再出现在报名下拉，历史报名不受影响）
        if (puRoleMapper.countSignupRefs(id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该档位已被报名记录引用，无法删除；请改为「停用」");
        }
        // 活动开放档位里还挂着的话一并清掉：否则报名下拉会指向一个不存在的档位
        activityPuRoleMapper.deleteByActivityIdAndRole(id);
        puRoleMapper.deleteById(id);
    }

    @Override
    public List<ActivityPuRoleVO> activityRoles(Long activityId) {
        ActActivity activity = accessGuard.requireActivity(activityId);
        return activityPuRoleMapper.findByActivity(activity.getId());
    }

    @Override
    @Transactional
    public void assignActivityRoles(Long activityId, PuRoleAssign dto) {
        ActActivity activity = accessGuard.requireActivity(activityId);
        accessGuard.assertCanManage(activity);
        ActActivityStatus status = ActActivityStatus.of(activity.getStatus());
        // 活动开始（进行中/已结束/已取消）后不允许再改档位：等于事后改规则
        if (status != ActActivityStatus.DRAFT && status != ActActivityStatus.OPEN) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + status.getText() + "）不允许调整 PU 档位，请在草稿或报名中阶段配置");
        }

        List<PuRoleAssign.Item> items = dto.getRoles() == null ? List.of() : dto.getRoles();
        if (!items.isEmpty()) {
            List<Long> roleIds = items.stream().map(PuRoleAssign.Item::getPuRoleId).distinct().toList();
            if (roleIds.size() != items.size()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "同一档位不能重复配置");
            }
            if (puRoleMapper.countByIds(roleIds) != roleIds.size()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "存在无效的 PU 档位 ID");
            }
            Set<Long> disabled = new HashSet<>();
            for (Long roleId : roleIds) {
                ActPuRole role = puRoleMapper.findById(roleId);
                if (role != null && STATUS_DISABLED == role.getStatus()) {
                    disabled.add(roleId);
                }
            }
            if (!disabled.isEmpty()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "已停用的档位不能新开放给活动: " + disabled);
            }
        }

        // 覆盖式写入：先清空再插入（同一事务），避免差量合并写出半新半旧的口径
        activityPuRoleMapper.deleteByActivity(activityId);
        for (PuRoleAssign.Item item : items) {
            ActActivityPuRole row = new ActActivityPuRole();
            row.setActivityId(activityId);
            row.setPuRoleId(item.getPuRoleId());
            // 可空 = 取档位默认值（空值有业务含义，故用 normalizeNullable）
            row.setPuScore(PuScoreRule.normalizeNullable(item.getPuScore(), "本活动该档位的分值"));
            activityPuRoleMapper.insert(row);
        }
        log.info("活动[{}] PU 档位已配置: 共 {} 档", activityId, items.size());
    }

    // ===== 私有助手 =====

    /**
     * 校验 PU 分值：非空、0~20、0.5 步进。
     *
     * @param score     待校验分值
     * @param fieldName 字段名（报错文案用，学生/老师能看懂是哪一项错了）
     * @return 已去尾零的分值（如 1.0 → 1.0，保持一位小数口径）
     */
    /** 分值校验统一走 PuScoreRule（全站唯一口径，见该类的类注释） */
    private BigDecimal requireValidScore(BigDecimal score, String fieldName) {
        return PuScoreRule.normalize(score, fieldName);
    }

    /** 状态兜底：只接受 0/1，其它值按启用处理（防前端传 2 这种脏值写进库） */
    private int normalizeStatus(Integer status) {
        return Integer.valueOf(STATUS_DISABLED).equals(status) ? STATUS_DISABLED : STATUS_ENABLED;
    }

    /** 实体 → VO（状态文案由后端产出，前端不写死映射） */
    private PuRoleVO toVO(ActPuRole role) {
        PuRoleVO vo = new PuRoleVO();
        vo.setId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setDefaultPu(role.getDefaultPu());
        vo.setSort(role.getSort());
        vo.setStatus(role.getStatus());
        vo.setStatusText(Integer.valueOf(STATUS_ENABLED).equals(role.getStatus()) ? "启用" : "停用");
        vo.setRemark(role.getRemark());
        vo.setCreateTime(role.getCreateTime());
        return vo;
    }
}
