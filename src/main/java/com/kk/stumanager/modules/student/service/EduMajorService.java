package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.dto.EduMajorQuery;
import com.kk.stumanager.modules.student.vo.EduMajorVO;

/**
 * 专业业务接口（手写 SQL 风格）。
 */
public interface EduMajorService {

    /** 分页查询（keyword 模糊 + collegeId 过滤，默认只查未删除；记录带学院名） */
    PageResult<EduMajorVO> page(EduMajorQuery query);

    /** 按 ID 查询（不存在抛 404；带学院名） */
    EduMajorVO findById(Long id);

    /** 新增（编码查重 + 学院存在性校验），返回新专业 ID */
    Long create(EduMajorCreate dto);

    /** 编辑（majorCode 不可改；collegeId 可改） */
    void update(Long id, EduMajorCreate dto);

    /** 软删除 */
    void delete(Long id);

    /** 彻底删除（仅限已软删） */
    void deleteHard(Long id);
}
