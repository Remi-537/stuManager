package com.kk.stumanager.modules.employment.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;

import java.util.List;

/**
 * 就业升学业务接口（第 40 课：学生填报型模块）。
 *
 * 数据范围规则：学生本人填报/查看、辅导员本班确认、书记/院长本院查看与统计。
 */
public interface EmploymentService {

    /** 学生填报（本人；一人一年一条），返回记录 ID */
    Long fill(EmploymentFillCreate dto);

    /** 我的就业信息分页（学生本人） */
    PageResult<EmploymentRecordVO> myPage(EmploymentRecordQuery query);

    /** 管理列表分页（辅导员本班、书记/院长本院） */
    PageResult<EmploymentRecordVO> page(EmploymentRecordQuery query);

    /** 辅导员确认/驳回（0→1 或 0→2） */
    void confirm(Long id, EmploymentConfirmCreate dto);

    /** 统计：按去向类型汇总已确认记录 */
    List<EmploymentStatsVO> stats(String graduateYear);
}