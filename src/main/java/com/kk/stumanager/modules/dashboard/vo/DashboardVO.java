package com.kk.stumanager.modules.dashboard.vo;

import com.kk.stumanager.modules.notice.vo.NoticeVO;
import lombok.Data;

import java.util.List;

/**
 * 仪表盘汇总返回
 *
 * 一次请求给齐首页所有数字，避免前端发 N 个请求。
 * 第 51 课改版：统计卡改为「党员 / 团员 / 学生 / 教师」四项数字化看板，
 * 社团与学生会不再出现在首页（组织数据在社团学生会模块里看）；
 * 待办数字移出本对象——它现在属于顶栏常驻角标，见 TodoCountVO。
 */
@Data
public class DashboardVO {

    /** 党员数（含预备党员，师生合计） */
    /** 业务字段：partyMemberCount */
    private Long partyMemberCount;

    /** 团员数（师生合计） */
    /** 在读学生数 */
    /** 业务字段：studentCount */
    private Long studentCount;

    /** 在职教师数 */
    /** 业务字段：teacherCount */
    private Long teacherCount;

    /** 最新公告（最多 5 条，已发布，按登录人可见范围） */
    /** 业务字段：latestNotices */
    private List<NoticeVO> latestNotices;

    /** 在读学生性别分布：男、女、未知。 */
    /** 业务字段：studentGenderStats */
    private List<DashboardChartItemVO> studentGenderStats;

    /** 党员人数按党支部分布，未填写支部的归入“未分配支部”。 */
    /** 业务字段：partyBranchStats */
    private List<DashboardChartItemVO> partyBranchStats;
}
