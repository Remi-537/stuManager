/*
 * ==================== 第 14 课 · 照抄区（抄完让 AI 清理本块） ====================
 * 文件：module/disc/entity/DiscRemoveStatus.java
 * 照抄方式：把下面每一行（去掉行首 //）敲进本文件；抄完告诉我，我清理注释。
 *
 * 【知识点①】两个状态机的衔接（本课核心）：
 *   解除申请有自己的生命周期（待审批→已批准/已驳回），批准时还要联动处分的状态机（已生效→已解除）。
 *   两个枚举各管各的转移表，联动点在 Service 里显式写：先校验 DiscRemoveStatus.canTransitTo(APPROVED)，
 *   再校验 DiscStatus.canTransitTo(REMOVED)，两层都合法才动手——每个状态机只对自己的规则负责。
 *
 * 【知识点②】REJECTED 是终态但允许"重提"：
 *   驳回 = 本次申请结束；学生重提 = 插入新行（新流程），绝不把旧行 REJECTED 改回 PENDING——
 *   旧记录留痕（审计），新记录走新流程。所以转移表里 REJECTED 无出边。
 * ----------------------------------------------------------------------------
 * package com.kk.stumanager.module.disc.entity;
 *
 * import java.util.Map;
 * import java.util.Set;
 *
 * public enum DiscRemoveStatus {
 *
 *     PENDING(0, "待审批"),
 *     APPROVED(1, "已批准"),
 *     REJECTED(2, "已驳回");
 *
 *     private final int code;
 *     private final String text;
 *
 *     DiscRemoveStatus(int code, String text) {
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
 *     // 静态工厂：状态码 → 枚举
 *     public static DiscRemoveStatus of(int code) {
 *         for (DiscRemoveStatus s : values()) {
 *             if (s.code == code) {
 *                 return s;
 *             }
 *         }
 *         throw new IllegalArgumentException("未知的解除申请状态码: " + code);
 *     }
 *
 *     // 转移表：待审批 → 已批准 / 已驳回；批准与驳回都是终态（重提=插新行）
 *     private static final Map<DiscRemoveStatus, Set<DiscRemoveStatus>> ALLOWED = Map.of(
 *             PENDING, Set.of(APPROVED, REJECTED),
 *             APPROVED, Set.of(),
 *             REJECTED, Set.of()
 *     );
 *
 *     // 判断"当前状态能否流转到 target"（先判空再 contains）
 *     public boolean canTransitTo(DiscRemoveStatus target) {
 *         Set<DiscRemoveStatus> allowed = ALLOWED.get(this);
 *         return allowed != null && allowed.contains(target);
 *     }
 * }
 * ============================================================================
 */
