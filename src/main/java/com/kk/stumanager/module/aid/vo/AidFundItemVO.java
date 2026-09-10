package com.kk.stumanager.module.aid.vo;

import com.kk.stumanager.module.aid.entity.AidFundItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资助项目响应模型
 *
 * <p>对应接口：GET /aid/fund/page（资助项目分页，全员可见）。
 *
 * <p>statusText 由 Service 用 AidFundStatus 翻译（编码入库、文案出库）；
 * 将来加"已申请人数/剩余名额"等统计字段只在 VO 加，不污染实体。
 */
@Data
public class AidFundItemVO {

    /** 资助项目ID（主键，不可为 null；来源：aid_fund_item.id） */
    private Long id;
    /** 项目名称（不可为 null，≤100 字符；来源：aid_fund_item.item_name） */
    private String itemName;
    /** 项目类型编码（不可为 null；字典 fund_type：grant助学金/inspire励志奖学金/subsidy困难补助/reduction学费减免/loan助学贷款；来源：aid_fund_item.fund_type） */
    private String fundType;
    /** 学年（不可为 null，≤20 字符，格式如 2025-2026；来源：aid_fund_item.academic_year） */
    private String academicYear;
    /** 名额（人）（不可为 null，取值 ≥0，0=不限；来源：aid_fund_item.quota） */
    private Integer quota;
    /** 人均金额（元）（不可为 null，DECIMAL(10,2) 精确到分，取值 >0；来源：aid_fund_item.amount） */
    private BigDecimal amount;
    /** 所需困难等级编码（可为 null，null=等级不限；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难；来源：aid_fund_item.difficulty_level） */
    private String difficultyLevel;
    /** 申请开始日期（不可为 null，格式 yyyy-MM-dd；来源：aid_fund_item.start_date） */
    private LocalDate startDate;
    /** 申请截止日期（不可为 null，格式 yyyy-MM-dd，不早于 startDate；来源：aid_fund_item.end_date） */
    private LocalDate endDate;
    /** 项目状态（不可为 null；0草稿 1报名中 2评审中 3已结束；来源：aid_fund_item.status，字典取自 AidFundStatus 枚举） */
    private Integer status;

    /** 项目状态文案（不可为 null；来源：Service 用 AidFundStatus.of(status).getText() 翻译，如 报名中） */
    private String statusText;

    /** 备注（可为 null，≤500 字符；来源：aid_fund_item.remark） */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：aid_fund_item.create_time） */
    private LocalDateTime createTime;

    /** 实体 -> VO 基础字段拷贝 */
    public static AidFundItemVO from(AidFundItem item) {
        AidFundItemVO vo = new AidFundItemVO();
        BeanUtils.copyProperties(item, vo);
        return vo;
    }
}
