package com.kk.stumanager.modules.employment.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentImportResult;
import com.kk.stumanager.modules.employment.dto.EmploymentImportRow;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.dto.EmploymentUpdateCreate;
import com.kk.stumanager.modules.employment.vo.EmploymentDetailExport;
import com.kk.stumanager.modules.employment.vo.EmploymentOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;

import java.io.InputStream;
import java.util.List;

/**
 * 就业升学业务接口（第 40 课立项；第 83 课改为纸质协议台账口径）。
 *
 * 数据范围规则：学生本人填报/查看、辅导员本班确认与维护、书记/院长本院查看与统计。
 */
public interface EmploymentService {

    /** 学生填报（本人；一人一年可多条协议），返回记录 ID */
    Long fill(EmploymentFillCreate dto);

    /** 我的就业协议分页（学生本人） */
    PageResult<EmploymentRecordVO> myPage(EmploymentRecordQuery query);

    /** 管理列表分页（辅导员本班、书记/院长本院） */
    PageResult<EmploymentRecordVO> page(EmploymentRecordQuery query);

    /** 辅导员确认/驳回（0→1 或 0→2） */
    void confirm(Long id, EmploymentConfirmCreate dto);

    /** 去向统计：每生最新一条未作废且已确认记录，按去向类型汇总 */
    List<EmploymentStatsVO> stats(String graduateYear);

    /** 班级总览：班级人数 + 申请纸质协议数 + 网签完成数 + 个体工商户数 + 完成百分比 */
    EmploymentOverviewVO overview(EmploymentRecordQuery query);

    /** 信息维护（辅导员/admin，导入后编辑） */
    void update(Long id, EmploymentUpdateCreate dto);

    /** 协议作废/恢复（辅导员/admin）：invalid 1=作废 0=恢复 */
    void setInvalid(Long id, Integer invalid);

    /** Excel 导入（逐行独立事务），返回统计与错误明细 */
    EmploymentImportResult importExcel(InputStream inputStream, String graduateYear);

    /**
     * 导入单行（行级事务，供导入循环经 Spring 代理调用）。
     *
     * @param allowedClassIds 辅导员可操作班级范围；admin 传 null 表示不限
     * @return true=新增；false=命中 upsert 键并更新
     */
    boolean importRow(EmploymentImportRow row, String graduateYear, List<Long> allowedClassIds);

    /** 导出明细数据准备（按数据范围全量查询，文件写出在 Controller） */
    List<EmploymentDetailExport> buildDetailExports(EmploymentRecordQuery query);
}
