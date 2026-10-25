package com.kk.stumanager.modules.activity.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.utils.AcademicYearUtils;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.entity.ActPuLedger;
import com.kk.stumanager.modules.activity.entity.ActSignup;
import com.kk.stumanager.modules.activity.mapper.ActPuLedgerMapper;
import com.kk.stumanager.modules.activity.mapper.ActSignupMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PU 流水写入器（第 60 课）——"签到/签退 → 待发放流水"的唯一入口。
 *
 * 【为什么单独抽出来】扫码签到、扫码签退、教师手动补签、教师补签退四条路径都要写这笔流水，
 * 而计分规则（角色档位优先、0 分不落库、唯一键幂等、学年按 9/1 口径定格）必须处处一致。
 * 复制四份的下场是"补签给了分、扫码没给"这类只在特定入口复现的脏数据。
 *
 * 【口径】签到/签退只产生 **待发放（status=0）**：是否给分、什么时候到账由主办组织管理员确认，
 * 学生端因此要分开展示"已到账 / 待发放"。
 */
@Slf4j
@Component
public class PuLedgerWriter {

    /** 来源类型：活动 */
    private static final int SOURCE_ACTIVITY = 1;

    private final ActPuLedgerMapper puLedgerMapper;
    private final ActSignupMapper signupMapper;

    public PuLedgerWriter(ActPuLedgerMapper puLedgerMapper, ActSignupMapper signupMapper) {
        this.puLedgerMapper = puLedgerMapper;
        this.signupMapper = signupMapper;
    }

    /**
     * 产生一条"待发放"PU 流水，并同步报名行的计分快照。
     *
     * @param activity 活动（取 id 与兜底单值）
     * @param signup   报名行（取学生 ID 与所选档位）
     * @return 本次计分的分值（仅用于前端文案）；ZERO = 本活动不计分或已计过分
     * @throws BusinessException 该生在本活动的 PU 已被撤销（唯一键不允许再插一条，需人工恢复）
     */
    public BigDecimal createPending(ActActivity activity, ActSignup signup) {
        BigDecimal score = resolveScore(activity, signup);
        if (score == null || score.compareTo(BigDecimal.ZERO) <= 0) {
            // 0 = 不计分：不落库的意义是"我的 PU"里不会出现一堆 0 分记录把明细刷屏
            return BigDecimal.ZERO;
        }
        ActPuLedger exists = puLedgerMapper.findBySource(SOURCE_ACTIVITY, activity.getId(), signup.getStudentId());
        if (exists != null) {
            if (Integer.valueOf(2).equals(exists.getStatus())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "你在本活动的 PU 已被撤销，无法再次计分；如需恢复请联系活动主办组织");
            }
            // 幂等：重复扫码 / 补签走过同一路径时直接返回，不产生第二条流水（唯一键也兜得住）
            return score;
        }
        LocalDate today = LocalDate.now();
        ActPuLedger ledger = new ActPuLedger();
        ledger.setStudentId(signup.getStudentId());
        ledger.setSourceType(SOURCE_ACTIVITY);
        ledger.setSourceId(activity.getId());
        ledger.setPuRoleId(signup.getPuRoleId());
        ledger.setPuScore(score);
        ledger.setStatus(0);                       // 待发放：等主办组织管理员确认
        ledger.setOccurDate(today);
        // 学年归属＝活动所属学年（发布时定格）；旧活动无学年时回退按发生日推导
        String year = activity.getAcademicYear();
        ledger.setAcademicYear(year == null || year.isBlank() ? academicYearOf(today) : year);
        ledger.setCreateTime(LocalDateTime.now());
        puLedgerMapper.insert(ledger);
        signupMapper.updatePuSnapshot(signup.getId(), score);
        return score;
    }

    /**
     * 解析本报名行的生效分值。
     *
     * <p>回落顺序：**报名所选档位的生效分值**（活动覆盖值 → 档位默认值）→ 活动兜底单值。
     * 最后一级是为了兼容"活动没开放任何档位"的兜底场景（此时学生报名不选角色）。
     *
     * @return 分值；null 表示不计分
     */
    public BigDecimal resolveScore(ActActivity activity, ActSignup signup) {
        if (signup.getPuRoleId() != null) {
            return signupMapper.findEffectivePuScore(activity.getId(), signup.getPuRoleId());
        }
        return activity.getPuScore();
    }

    /**
     * 学年口径：9/1 ~ 次年 8/31，按**发生日期**归属。
     *
     * <p>活动 PU 以活动所属学年为准；这里仅用于旧活动（无学年）的兜底推导。
     *
     * @param date 发生日期
     * @return 形如 2026-2027 的学年字符串
     */
    public String academicYearOf(LocalDate date) {
        return AcademicYearUtils.of(date);
    }
}
