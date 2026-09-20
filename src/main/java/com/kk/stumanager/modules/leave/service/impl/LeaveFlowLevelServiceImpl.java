package com.kk.stumanager.modules.leave.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.leave.dto.LeaveFlowLevelSave;
import com.kk.stumanager.modules.leave.entity.LeaveFlowLevel;
import com.kk.stumanager.modules.leave.mapper.LeaveFlowLevelMapper;
import com.kk.stumanager.modules.leave.service.LeaveFlowLevelService;
import com.kk.stumanager.modules.leave.vo.LeaveFlowLevelVO;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.service.SysRoleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批层级配置实现（第 57 课）。
 *
 * 【保存策略：覆盖式全量替换】配置本身是一个有序列表，逐条 upsert 会留下"被删掉的旧级别"，
 * 于是全量 DELETE + INSERT（同事务）。leave_apply.current_level 存的是**序号**不是外键，
 * 所以替换配置不会破坏历史单据的级别指向。
 *
 * 【校验：宁可拒绝，也不接受一个跑不通的流程】
 *   ① 级别数 ≥1；
 *   ② 每级角色非空，且只能是"有审批数据范围"的角色（辅导员/院长/学工书记/管理员）；
 *   ③ 天数上限必须**严格递增**（否则后面的级别永远进不去）；
 *   ④ 只有最后一级允许不设上限（中间级别设 null 会让后级成为死配置）。
 */
@Service
public class LeaveFlowLevelServiceImpl implements LeaveFlowLevelService {

    /** 允许作为审批人的角色：只有这几个角色有"审批"语义的数据范围 */
    private static final List<String> ALLOWED_ROLE_CODES =
            List.of("admin", "dean", "secretary", "counselor");

    private final LeaveFlowLevelMapper leaveFlowLevelMapper;
    private final SysRoleService sysRoleService;

    public LeaveFlowLevelServiceImpl(LeaveFlowLevelMapper leaveFlowLevelMapper, SysRoleService sysRoleService) {
        this.leaveFlowLevelMapper = leaveFlowLevelMapper;
        this.sysRoleService = sysRoleService;
    }

    @Override
    public List<LeaveFlowLevelVO> listLevels() {
        Map<String, String> roleNames = roleNameMap();
        List<LeaveFlowLevelVO> list = new ArrayList<>();
        for (LeaveFlowLevel level : leaveFlowLevelMapper.findAllOrderByLevelNo()) {
            list.add(toVO(level, roleNames));
        }
        return list;
    }

    @Override
    public LeaveFlowLevel findLevel(int levelNo) {
        for (LeaveFlowLevel level : leaveFlowLevelMapper.findAllOrderByLevelNo()) {
            if (level.getLevelNo() != null && level.getLevelNo() == levelNo) return level;
        }
        return null;
    }

    @Override
    public int maxLevelNo() {
        int max = 0;
        for (LeaveFlowLevel level : leaveFlowLevelMapper.findAllOrderByLevelNo()) {
            if (level.getLevelNo() != null && level.getLevelNo() > max) max = level.getLevelNo();
        }
        return max;
    }

    @Override
    @Transactional
    public void replaceLevels(List<LeaveFlowLevelSave> levels) {
        validate(levels);
        leaveFlowLevelMapper.deleteAll();
        int levelNo = 1;
        for (LeaveFlowLevelSave item : levels) {
            LeaveFlowLevel entity = new LeaveFlowLevel();
            entity.setLevelNo(levelNo++);
            entity.setRoleCodes(String.join(",", distinctCodes(item.getRoleCodes())));
            entity.setMaxDays(item.getMaxDays());
            entity.setRemark(item.getRemark());
            entity.setCreateTime(LocalDateTime.now());
            leaveFlowLevelMapper.insert(entity);
        }
    }

    @Override
    public List<String> roleCodesOf(int levelNo) {
        LeaveFlowLevel level = findLevel(levelNo);
        return level == null ? List.of() : splitCodes(level.getRoleCodes());
    }

    @Override
    public String levelText(int levelNo) {
        List<String> codes = roleCodesOf(levelNo);
        if (codes.isEmpty()) return "第" + levelNo + "级";
        Map<String, String> roleNames = roleNameMap();
        String roles = codes.stream().map(code -> roleName(roleNames, code)).distinct()
                .reduce((a, b) -> a + "、" + b).orElse("");
        return "第" + levelNo + "级 · " + roles;
    }

    @Override
    public List<Integer> levelNosForRoles(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) return List.of();
        List<Integer> result = new ArrayList<>();
        for (LeaveFlowLevel level : leaveFlowLevelMapper.findAllOrderByLevelNo()) {
            List<String> levelRoles = splitCodes(level.getRoleCodes());
            if (roleCodes.stream().anyMatch(levelRoles::contains)) result.add(level.getLevelNo());
        }
        return result;
    }

    // ===== 私有助手 =====

    private void validate(List<LeaveFlowLevelSave> levels) {
        if (levels == null || levels.isEmpty()) {
            throw new BusinessException("审批流程至少要有一个层级");
        }
        BigDecimal previous = null;
        for (int i = 0; i < levels.size(); i++) {
            LeaveFlowLevelSave item = levels.get(i);
            boolean last = i == levels.size() - 1;
            List<String> codes = distinctCodes(item.getRoleCodes());
            if (codes.isEmpty()) {
                throw new BusinessException("第 " + (i + 1) + " 级至少要选择一个审批角色");
            }
            for (String code : codes) {
                if (!ALLOWED_ROLE_CODES.contains(code)) {
                    throw new BusinessException("第 " + (i + 1) + " 级存在不可用于审批的角色: " + code);
                }
            }
            BigDecimal maxDays = item.getMaxDays();
            // 只有最后一级可以不设上限；中间级别留空会让后级永远进不去（死配置）
            if (maxDays == null) {
                if (!last) throw new BusinessException("只有最后一级可以不设天数上限");
                continue;
            }
            if (maxDays.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("第 " + (i + 1) + " 级的天数上限不能为负数");
            }
            if (previous != null && maxDays.compareTo(previous) <= 0) {
                throw new BusinessException("天数上限必须逐级递增（第 " + (i + 1) + " 级不大于上一级）");
            }
            previous = maxDays;
        }
    }

    private LeaveFlowLevelVO toVO(LeaveFlowLevel level, Map<String, String> roleNames) {
        List<String> codes = splitCodes(level.getRoleCodes());
        LeaveFlowLevelVO vo = new LeaveFlowLevelVO();
        vo.setLevelNo(level.getLevelNo());
        vo.setRoleCodes(codes);
        vo.setRoleText(codes.stream().map(code -> roleName(roleNames, code)).distinct()
                .reduce((a, b) -> a + "、" + b).orElse(""));
        vo.setLevelText("第" + level.getLevelNo() + "级 · " + vo.getRoleText());
        vo.setMaxDays(level.getMaxDays());
        vo.setRemark(level.getRemark());
        return vo;
    }

    private List<String> distinctCodes(List<String> codes) {
        if (codes == null) return List.of();
        Map<String, Boolean> ordered = new LinkedHashMap<>();
        for (String code : codes) {
            if (code != null && !code.isBlank()) ordered.putIfAbsent(code.trim(), Boolean.TRUE);
        }
        return new ArrayList<>(ordered.keySet());
    }

    private List<String> splitCodes(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
    }

    private Map<String, String> roleNameMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (SysRole role : sysRoleService.findAll()) {
            if (role.getRoleCode() != null && role.getRoleName() != null) {
                map.putIfAbsent(role.getRoleCode(), role.getRoleName());
            }
        }
        return map;
    }

    private String roleName(Map<String, String> roleNames, String code) {
        String name = roleNames.get(code);
        return (name == null || name.isBlank()) ? code : name;
    }
}
