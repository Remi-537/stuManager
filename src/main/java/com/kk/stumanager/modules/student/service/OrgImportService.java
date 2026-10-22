package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.modules.student.dto.OrgImportMode;
import com.kk.stumanager.modules.student.dto.OrgImportPreviewVO;
import com.kk.stumanager.modules.student.dto.OrgImportResultVO;

import java.io.InputStream;

/** 学院 / 专业 / 班级 三合一导入。 */
public interface OrgImportService {

    /** 只校验、不写库。 */
    OrgImportPreviewVO preview(InputStream inputStream, OrgImportMode mode);

    /**
     * 整批提交：先按 preview 同一套规则校验，全部通过后在一个事务内
     * 按 学院 → 专业 → 班级 写入；任一行失败整体回滚。
     */
    OrgImportResultVO commit(InputStream inputStream, OrgImportMode mode);
}
