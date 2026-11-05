package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.modules.student.dto.OrgImportMode;
import com.kk.stumanager.modules.student.dto.OrgImportPreviewVO;
import com.kk.stumanager.modules.student.dto.OrgImportResultVO;

import java.io.InputStream;
import java.util.Map;

/** 学院 / 专业 / 班级 三合一导入。 */
public interface OrgImportService {

    /** 只校验、不写库。 */
    default OrgImportPreviewVO preview(InputStream inputStream, OrgImportMode mode) {
        return preview(inputStream, mode, Map.of());
    }

    /**
     * 只校验、不写库；collegeMappings 用于「学院缺失」时用户确认的编码 → 实际学院 ID。
     */
    OrgImportPreviewVO preview(InputStream inputStream, OrgImportMode mode, Map<String, Long> collegeMappings);

    /**
     * 整批提交：先按 preview 同一套规则校验，全部通过后在一个事务内
     * 按 学院 → 专业 → 班级 写入；任一行失败整体回滚。
     */
    default OrgImportResultVO commit(InputStream inputStream, OrgImportMode mode) {
        return commit(inputStream, mode, Map.of());
    }

    /**
     * 整批提交；collegeMappings 同 preview。
     */
    OrgImportResultVO commit(InputStream inputStream, OrgImportMode mode, Map<String, Long> collegeMappings);
}
