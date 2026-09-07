package com.kk.stumanager.module.aid.vo;

import com.kk.stumanager.module.aid.entity.AidFundItem;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资助项目出参 VO。
 * statusText 由 Service 用 AidFundStatus 翻译（编码入库、文案出库）；
 * 将来加"已申请人数/剩余名额"等统计字段只在 VO 加，不污染实体。
 */
@Data
public class AidFundItemVO {

    private Long id;
    private String itemName;
    private String fundType;
    private String academicYear;
    private Integer quota;
    private BigDecimal amount;
    private String difficultyLevel;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private String remark;
    private LocalDateTime createTime;

    /** 实体 -> VO 基础字段拷贝 */
    public static AidFundItemVO from(AidFundItem item) {
        AidFundItemVO vo = new AidFundItemVO();
        BeanUtils.copyProperties(item, vo);
        return vo;
    }
}
