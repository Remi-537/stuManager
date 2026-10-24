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
import com.kk.stumanager.modules.activity.mapper.ActSignupMapper;
import com.kk.stumanager.modules.activity.service.ActivityAccessGuard;
import com.kk.stumanager.modules.activity.service.PuRoleService;
import com.kk.stumanager.modules.activity.vo.ActivityPuRoleVO;
import com.kk.stumanager.modules.activity.vo.PuRoleVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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
    private final ActSignupMapper signupMapper;
    private final ActivityAccessGuard accessGuard;

    public PuRoleServiceImpl(ActPuRoleMapper puRoleMapper,
                             ActActivityPuRoleMapper activityPuRoleMapper,
                             ActSignupMapper signupMapper,
                             ActivityAccessGuard accessGuard) {
        this.puRoleMapper = puRoleMapper;
        this.activityPuRoleMapper = activityPuRoleMapper;
        this.signupMapper = signupMapper;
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
        // 活动专属身份只属于某个活动，由发布者在该活动里维护；管理员改全局模板时不能误伤
        if (exists.getActivityId() != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该身份属于具体活动，请在活动详情中修改");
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
        if (exists.getActivityId() != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该身份属于具体活动，请在活动内移除即可");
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

        // 1. 先校验并解析出每项最终对应哪个身份（复用全局模板 / 复用本活动身份 / 新建本活动身份）
        List<ResolvedRole> resolved = new ArrayList<>(items.size());
        Set<String> names = new HashSet<>();
        int index = 0;
        for (PuRoleAssign.Item item : items) {
            String name = item.getRoleName() == null ? "" : item.getRoleName().trim();
            if (name.isEmpty()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "参与身份名称不能为空");
            }
            if (name.length() > 30) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "参与身份名称最长 30 字: " + name);
            }
            if (!names.add(name)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "参与身份名称不能重复: " + name);
            }

            ActPuRole exists = null;
            if (item.getPuRoleId() != null) {
                exists = puRoleMapper.findById(item.getPuRoleId());
                if (exists == null) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            "参与身份不存在: id=" + item.getPuRoleId());
                }
                // 只能引用全局模板或本活动自己的身份；别的活动的身份不能拿来用
                if (exists.getActivityId() != null && !exists.getActivityId().equals(activityId)) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "不能引用其他活动的参与身份");
                }
                if (exists.getActivityId() == null && Integer.valueOf(STATUS_DISABLED).equals(exists.getStatus())) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            "已停用的身份不能开放给活动: " + exists.getRoleName());
                }
            }

            BigDecimal score = item.getPuScore() != null
                    ? PuScoreRule.normalize(item.getPuScore(), "「" + name + "」的分值")
                    : (exists == null ? BigDecimal.ZERO : defaultScoreOf(exists));
            resolved.add(new ResolvedRole(exists, name, score, index++));
        }

        // 2. 覆盖式写入前先记下旧身份，保存后清理不再使用且无人报名的活动专属身份
        List<Long> oldRoleIds = activityPuRoleMapper.findOpenRoleIds(activityId);

        activityPuRoleMapper.deleteByActivity(activityId);
        Set<Long> targetIds = new HashSet<>();
        for (ResolvedRole row : resolved) {
            Long roleId = resolveRoleId(activityId, row);
            if (!targetIds.add(roleId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "同一参与身份不能重复配置");
            }
            ActActivityPuRole mapping = new ActActivityPuRole();
            mapping.setActivityId(activityId);
            mapping.setPuRoleId(roleId);
            mapping.setPuScore(row.score());
            activityPuRoleMapper.insert(mapping);
        }

        // 3. 被移除的活动专属身份：没人报名就物理删除；有报名历史则保留（历史名单还要显示名称）
        for (Long oldId : oldRoleIds) {
            if (targetIds.contains(oldId)) continue;
            ActPuRole old = puRoleMapper.findById(oldId);
            if (old == null || !activityId.equals(old.getActivityId())) continue;
            if (puRoleMapper.countSignupRefs(oldId) == 0) {
                puRoleMapper.deleteById(oldId);
            }
        }
        log.info("活动[{}] 参与身份已配置: 共 {} 项", activityId, resolved.size());
    }

    /**
     * 把一项配置落成具体身份 ID。
     *
     * <p>三种情况：新建活动专属身份；更新本活动身份；复用全局模板。
     * 全局模板被改名时**派生**一份本活动专属身份并迁移本活动报名指向，
     * 保证「改这个活动的身份名」不会串改其他活动。
     */
    private Long resolveRoleId(Long activityId, ResolvedRole row) {
        ActPuRole exists = row.exists();
        if (exists == null) {
            return createScopedRole(activityId, row.name(), row.score(), 100 + row.index());
        }
        if (exists.getActivityId() != null) {
            boolean nameChanged = !row.name().equals(exists.getRoleName());
            boolean scoreChanged = exists.getDefaultPu() == null
                    || row.score().compareTo(exists.getDefaultPu()) != 0;
            if (nameChanged || scoreChanged) {
                ActPuRole upd = new ActPuRole();
                upd.setId(exists.getId());
                upd.setActivityId(activityId);
                upd.setRoleName(row.name());
                upd.setDefaultPu(row.score());
                upd.setSort(exists.getSort() == null ? 100 + row.index() : exists.getSort());
                puRoleMapper.updateScoped(upd);
            }
            return exists.getId();
        }
        // 全局模板：沿用原名直接复用；改名则派生活动专属身份
        if (row.name().equals(exists.getRoleName())) {
            return exists.getId();
        }
        Long newId = createScopedRole(activityId, row.name(), row.score(),
                exists.getSort() == null ? 100 + row.index() : exists.getSort());
        // 本活动已有报名跟着换指向，避免名单里一半旧名一半新名；其他活动不受影响
        signupMapper.reassignPuRole(activityId, exists.getId(), newId);
        return newId;
    }

    /** 新建活动专属身份（编码自动生成，发布者只关心名称与分值） */
    private Long createScopedRole(Long activityId, String name, BigDecimal score, int sort) {
        ActPuRole role = new ActPuRole();
        role.setActivityId(activityId);
        role.setRoleCode("act" + activityId + "_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        role.setRoleName(name);
        role.setDefaultPu(score);
        role.setSort(sort);
        role.setStatus(STATUS_ENABLED);
        puRoleMapper.insert(role);
        return role.getId();
    }

    private BigDecimal defaultScoreOf(ActPuRole role) {
        return role.getDefaultPu() == null ? BigDecimal.ZERO : role.getDefaultPu();
    }

    /** 解析后的一项：已有身份（可空）+ 自定义名称 + 本活动分值 + 提交顺序 */
    private record ResolvedRole(ActPuRole exists, String name, BigDecimal score, int index) {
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
