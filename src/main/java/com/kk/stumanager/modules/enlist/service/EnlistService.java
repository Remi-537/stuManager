package com.kk.stumanager.modules.enlist.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistAttachmentInput;
import com.kk.stumanager.modules.enlist.dto.EnlistEditDTO;
import com.kk.stumanager.modules.enlist.dto.EnlistFamilyImport;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistPoliticalQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRosterImport;
import com.kk.stumanager.modules.enlist.dto.EnlistTuitionImport;
import com.kk.stumanager.modules.enlist.entity.EnlistPoliticalReview;
import com.kk.stumanager.modules.enlist.vo.EnlistAttachmentVO;
import com.kk.stumanager.modules.enlist.vo.EnlistCompensationExport;
import com.kk.stumanager.modules.enlist.vo.EnlistFamilyExport;
import com.kk.stumanager.modules.enlist.vo.EnlistGrantExport;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalExport;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRosterExport;
import com.kk.stumanager.modules.enlist.vo.EnlistTuitionExport;

import java.io.InputStream;
import java.util.List;

/**
 * 征兵入伍业务接口（第 38 课：学生申请型模块；第 75 课扩展花名册与学费资助）。
 *
 * 数据范围规则：学生本人（登记/我的应征/本人材料）、辅导员本班（初审/信息维护）、
 * 书记/院长本院（终审/驳回/入伍/导入导出）、admin 全量。
 */
public interface EnlistService {

    /** 学生登记应征（本人；一人一年一条在途查重），返回登记 ID */
    Long apply(EnlistApplyCreate dto);

    /** 我的应征分页（学生本人记录，按登记时间倒序） */
    PageResult<EnlistRecordVO> myPage(EnlistRecordQuery query);

    /** 管理列表分页（辅导员本班、书记/院长本院） */
    PageResult<EnlistRecordVO> page(EnlistRecordQuery query);

    /** 详情（学生仅本人；教师按数据范围），含材料附件 */
    EnlistRecordVO detail(Long id);

    /** 教师维护花名册/学费资助字段（全量提交，null 即清空） */
    void update(Long id, EnlistEditDTO dto);

    /** 追加材料附件（学生本人或范围内教师） */
    EnlistAttachmentVO addAttachment(Long id, EnlistAttachmentInput input);

    /** 删除材料附件（学生本人或范围内教师） */
    void deleteAttachment(Long id, Long attachmentId);

    /** 导入花名册（按学号匹配学生；多 Sheet 自动识别花名册/政审统计/信息采集表），返回逐行结果 */
    EnlistImportResult importRoster(InputStream inputStream, Integer source, String applyYear);

    /** 导入学费资助汇总（按身份证号匹配学生；多 Sheet 自动识别减免/补偿/助学金布局），返回逐行结果 */
    EnlistImportResult importTuition(InputStream inputStream, Integer source, String applyYear);

    /** 花名册单行落库（导入循环经代理调用，每行一个事务） */
    void importRosterRow(EnlistRosterImport row, Integer source, String applyYear);

    /** 学费资助单行落库（导入循环经代理调用，每行一个事务） */
    void importTuitionRow(EnlistTuitionImport row, Integer source, String applyYear);

    /** 学费补偿单行落库（第 81 课，每行一个事务） */
    void importCompensationRow(EnlistTuitionImport row, Integer source, String applyYear);

    /** 助学金单行落库（第 81 课，每行一个事务） */
    void importGrantRow(EnlistTuitionImport row, Integer source, String applyYear);

    /** 信息采集表单行落库：只覆盖家长/优待金字段（第 81 课，每行一个事务） */
    void importFamilyRow(EnlistFamilyImport row, String applyYear);

    /** 政审统计单行落库（第 81 课，每行一个事务） */
    void importPoliticalRow(EnlistPoliticalReview review, String applyYear);

    /** 花名册导出数据（数据范围与分页一致，全量不分页） */
    List<EnlistRosterExport> buildRosterExportRows(EnlistRecordQuery query);

    /** 学费减免汇总导出数据（数据范围与分页一致，全量不分页；仅含有减免数据的记录） */
    List<EnlistTuitionExport> buildTuitionExportRows(EnlistRecordQuery query);

    /** 学费补偿汇总导出数据（第 81 课；仅含有补偿数据的记录） */
    List<EnlistCompensationExport> buildCompensationExportRows(EnlistRecordQuery query);

    /** 助学金汇总导出数据（第 81 课；仅含有助学金数据的记录） */
    List<EnlistGrantExport> buildGrantExportRows(EnlistRecordQuery query);

    /** 信息采集表导出数据（第 81 课；含家长/优待金字段，全部范围内记录） */
    List<EnlistFamilyExport> buildFamilyExportRows(EnlistRecordQuery query);

    /** 政审统计分页（admin 全量、书记/院长本院、辅导员本班，按导入行的班级/学院文本匹配） */
    PageResult<EnlistPoliticalVO> pagePolitical(EnlistPoliticalQuery query);

    /** 政审统计导出数据（数据范围与分页一致，全量不分页） */
    List<EnlistPoliticalExport> buildPoliticalExportRows(EnlistPoliticalQuery query);

    /** 辅导员初审（已登记 → 初审通过） */
    void confirm(Long id, String opinion);

    /** 书记/院长终审（初审通过 → 终审通过，站内通知学生） */
    void audit(Long id, String opinion);

    /** 驳回（已登记/初审通过 → 已驳回，站内通知学生） */
    void reject(Long id, EnlistRejectCreate dto);

    /** 标记已入伍（终审通过 → 已入伍，站内通知学生） */
    void complete(Long id);
}
