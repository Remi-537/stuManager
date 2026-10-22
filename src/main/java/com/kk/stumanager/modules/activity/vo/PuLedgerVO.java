package com.kk.stumanager.modules.activity.vo;

import com.kk.stumanager.modules.activity.entity.PuLedgerStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PU 流水响应模型（第 60 课）——学生端"我的 PU"与教师端学生明细共用。
 *
 * 字段命名与前端既有约定对齐（sourceName/puScore/statusText/occurDate），
 * 其中 `sourceName` 是**活动标题**这类人话，而不是让前端拿 sourceId 再去查一遍。
 */
@Data
public class PuLedgerVO {

    /** 流水 ID */
    /** 记录ID */
    private Long id;

    /** 来源：1活动 2组织任职 3其他 */
    /** 业务字段：sourceType */
    private Integer sourceType;

    /** 来源类型文案（如"活动"） */
    /** 业务字段：sourceTypeText */
    private String sourceTypeText;

    /** 来源业务 ID（活动时为活动 ID；冲正行为 null） */
    /** 业务字段：sourceId */
    private Long sourceId;

    /** 来源名称（活动标题；取不到时为"活动#id"） */
    /** 业务字段：sourceName */
    private String sourceName;

    /** 角色档位名称（活动来源有档位时填充） */
    /** 业务字段：roleName */
    private String roleName;

    /** 分值（冲正行为负数） */
    /** 业务字段：puScore */
    private BigDecimal puScore;

    /** 发放状态：0待发放 1已到账 2已撤销 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 发放状态文案 */
    /** 状态文案 */
    private String statusText;

    /** 发生日期 */
    /** 业务字段：occurDate */
    private LocalDate occurDate;

    /** 学年（如 2026-2027） */
    /** 业务字段：academicYear */
    private String academicYear;

    /** 冲正指向的原流水 ID（非冲正行为 null） */
    /** 业务字段：reverseOf */
    private Long reverseOf;

    /** 发放时间 */
    /** 业务字段：issueTime */
    private LocalDateTime issueTime;

    /** 发放人姓名 */
    /** 业务字段：issueByName */
    private String issueByName;

    /** 发放备注 / 一般备注 */
    /** 备注 */
    private String remark;

    /** 待发放时的提示："等待<组织名>发放" */
    /** 业务字段：pendingNote */
    private String pendingNote;

    /**
     * 补全展示文案（编码入库、文案出库：前端不写死 0/1/2 的中文映射）。
     *
     * 同时兜住一个展示缺口：冲正行的 source_id 为 NULL（唯一键约束所迫），
     * 拿不到活动标题，因此这里补成"撤销冲正"而不是让前端显示空白。
     */
    public void fillTexts() {
        this.sourceTypeText = switch (sourceType == null ? -1 : sourceType) {
            case 1 -> "活动";
            case 2 -> "组织任职";
            case 3 -> "其他";
            default -> "未知";
        };
        this.statusText = PuLedgerStatus.textOf(status);
        if ((sourceName == null || sourceName.isBlank()) && reverseOf != null) {
            this.sourceName = "撤销冲正（原流水 #" + reverseOf + "）";
        }
        if (status != null && status == PuLedgerStatus.PENDING.getCode()) {
            this.pendingNote = "等待主办组织确认发放后到账";
        }
    }
}
