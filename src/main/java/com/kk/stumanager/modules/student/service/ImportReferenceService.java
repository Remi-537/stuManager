package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.excel.ImportReferenceRow;

import java.util.List;

/**
 * 导入模板的“基础编码参照”数据源。
 *
 * <p>只读当前未删除的学院/专业/班级，按 学院 → 专业 → 班级 排序。
 * 所有业务导入模板共用这一份数据，避免各 Controller 重复拼装。</p>
 */
public interface ImportReferenceService {

    /** 当前可用的学院/专业/班级编码与名称。 */
    List<ImportReferenceRow> list();
}
