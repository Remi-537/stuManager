package com.kk.stumanager.modules.aid.vo;

import com.kk.stumanager.modules.aid.entity.AidFundItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资助项目响应模型
 *
 * 对应接口：GET /aid/fund/page（资助项目分页，全员可见）。
 */
@Data
public class AidFundItemVO {

    /** 资助项目 ID */
    /** 记录ID */
    private Long id;
    /** 项目名称（≤100 字符） */
    /** 业务字段：itemName */
    private String itemName;
    /** 项目类型编码（字典 fund_type：grant助学金/inspire励志奖学金/subsidy困难补助/reduction学费减免/loan助学贷款） */
    /** 业务字段：fundType */
    private String fundType;
    /** 学年（如 2025-2026） */
    /** 业务字段：academicYear */
    private String academicYear;

    /** 主办学院 ID（第 43 课项目院级化） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 主办学院名称（列表子查询回显） */
    /** 学院名称 */
    private String collegeName;
    /** 名额（人），0=不限 */
    /** 业务字段：quota */
    private Integer quota;
    /** 人均金额（元），精确到分 */
    /** 业务字段：amount */
    private BigDecimal amount;
    /** 所需困难等级编码（null=等级不限；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难） */
    /** 业务字段：difficultyLevel */
    private String difficultyLevel;
    /** 申请开始日期（格式 yyyy-MM-dd） */
    /** 业务字段：startDate */
    private LocalDate startDate;
    /** 申请截止日期（格式 yyyy-MM-dd，不早于 startDate） */
    /** 业务字段：endDate */
    private LocalDate endDate;
    /** 项目状态（0草稿 1报名中 2评审中 3已结束） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 项目状态文案（如 报名中） */
    /** 状态文案 */
    private String statusText;

    /** 备注（可空，≤500 字符） */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 实体 -> VO 基础字段拷贝 */
    public static AidFundItemVO from(AidFundItem item) {
        AidFundItemVO vo = new AidFundItemVO();
        BeanUtils.copyProperties(item, vo);
        return vo;
    }
}
