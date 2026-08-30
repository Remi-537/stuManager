package com.kk.stumanager.module.student.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduClassCreate;
import com.kk.stumanager.module.student.dto.EduClassQuery;
import com.kk.stumanager.module.student.vo.EduClassVO;

/**
 * 班级业务接口（手写 SQL 风格）。
 *
 * 本课新知识点（与专业模块的两处差异）：
 * ① 分页条件多 majorId / grade 两个过滤；
 * ② create/update 做三级一致性校验：专业必须属于所选学院。
 */
public interface EduClassService {

    /** 分页查询（keyword 模糊 + collegeId/majorId/grade 过滤，默认只查未删除；记录带学院名+专业名） */
    PageResult<EduClassVO> page(EduClassQuery query);

    /** 按 ID 查询（不存在抛 404；带学院名+专业名） */
    EduClassVO findById(Long id);

    /** 新增（编码查重 + 学院/专业存在性 + 一致性校验），返回新班级 ID */
    Long create(EduClassCreate dto);

    /** 编辑（classCode 不可改；collegeId/majorId 可改，同样过一致性校验） */
    void update(Long id, EduClassCreate dto);

    /** 软删除 */
    void delete(Long id);

    /** 彻底删除（口径与学院/专业模块统一，见 impl TODO-6） */
    void deleteHard(Long id);
}
