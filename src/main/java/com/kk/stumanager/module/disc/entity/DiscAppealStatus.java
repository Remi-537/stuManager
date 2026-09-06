/*
 * ==================== 第 14 课 · 照抄区（抄完让 AI 清理本块） ====================
 * 文件：module/disc/entity/DiscAppealStatus.java
 * 照抄方式：把下面每一行（去掉行首 //）敲进本文件；抄完整个文件后告诉我，我清理注释。
 *
 * 【知识点】什么时候需要"状态转移表"，什么时候不需要？
 *   对比 DiscStatus（第 13 课）：决定流转有严格顺序（决定中→已生效→已解除），必须用 ALLOWED 表守住。
 *   申诉只有"待处理→已处理"两态一次流转，没有跳步风险——普通枚举 + 字段就够。
 *   原则：规则复杂才上转移表，两态一次流转别过度设计（简单即正确）。
 * ----------------------------------------------------------------------------
 * package com.kk.stumanager.module.disc.entity;
 *
 * public enum DiscAppealStatus {
 *
 *     PENDING(0, "待处理"),
 *     HANDLED(1, "已处理");
 *
 *     private final int code;
 *     private final String text;
 *
 *     DiscAppealStatus(int code, String text) {
 *         this.code = code;
 *         this.text = text;
 *     }
 *
 *     public int getCode() {
 *         return code;
 *     }
 *
 *     public String getText() {
 *         return text;
 *     }
 *
 *     // 静态工厂：状态码 → 枚举（未知码抛异常，防御式编程）
 *     public static DiscAppealStatus of(int code) {
 *         for (DiscAppealStatus s : values()) {
 *             if (s.code == code) {
 *                 return s;
 *             }
 *         }
 *         throw new IllegalArgumentException("未知的申诉状态码: " + code);
 *     }
 * }
 * ============================================================================
 */
