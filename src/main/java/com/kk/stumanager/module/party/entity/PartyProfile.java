package com.kk.stumanager.module.party.entity;

// ============================================================
// 第 17 课 · 党团模块 实体文件之一
// 说明：类声明已写好；下面 9 个字段由你写——每行去掉「// 」照敲，
//       上方注释是字段用途。写完本文件即可 mvn compile 验证。
// ============================================================
import lombok.Data;

@Data
public class PartyProfile {

    // ── ① 主键 ────────────────────────────────────────────────
    // 自增主键，insert 后回填（useGeneratedKeys）
    // private Long id;

    // ── ② 归属（数据权限核心）─────────────────────────────────
    // 学生档案ID：辅导员本班/书记本院/学生本人 的范围判断全靠它 JOIN
    // private Long studentId;

    // ── ③ 身份与支部信息 ──────────────────────────────────────
    // 档案身份码：1党员 2预备党员 3团员（PartyProfileType 枚举）
    // private Integer profileType;
    // 所在支部，如 计算机学院学生第一党支部
    // private String branchName;
    // 入团/入党日期（LocalDate：只要年月日，不要时分秒）
    // private java.time.LocalDate joinDate;
    // 备注
    // private String remark;

    // ── ④ 通用审计字段 ────────────────────────────────────────
    // 逻辑删除：0正常 1已删除
    // private Integer deleted;
    // 创建时间
    // private java.time.LocalDateTime createTime;
}
