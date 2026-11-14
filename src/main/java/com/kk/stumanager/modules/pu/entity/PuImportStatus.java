package com.kk.stumanager.modules.pu.entity;

/**
 * PU 截图导入状态机。
 *
 * 0 待识别 → 1 识别中 → 2 待审核 → 3 已生效（或 4 已驳回）
 *           └→ 5 识别失败（学生可重新上传）
 * 新的生效记录会把旧的生效记录置为 6 已被替换。
 *
 * 约束（数据库生成列唯一键保证）：
 *  - 每生每学年最多一条 status∈{0,1,2} 的待处理记录；
 *  - 每生每学年最多一条 status=3 的生效记录。
 */
public final class PuImportStatus {

    public static final int PENDING = 0;
    public static final int RECOGNIZING = 1;
    public static final int REVIEWING = 2;
    public static final int ACTIVE = 3;
    public static final int REJECTED = 4;
    public static final int FAILED = 5;
    public static final int REPLACED = 6;

    private PuImportStatus() {
    }

    /** 码 → 展示文案（未知码原样返回，列表不因脏数据 500）。 */
    public static String textOf(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case PENDING -> "待识别";
            case RECOGNIZING -> "识别中";
            case REVIEWING -> "待审核";
            case ACTIVE -> "已生效";
            case REJECTED -> "已驳回";
            case FAILED -> "识别失败";
            case REPLACED -> "已被替换";
            default -> "未知(" + status + ")";
        };
    }

    /** 是否为待处理（占用 pending 唯一位）。 */
    public static boolean isPending(Integer status) {
        return status != null && (status == PENDING || status == RECOGNIZING || status == REVIEWING);
    }
}