package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduCollegeQuery;
import com.kk.stumanager.modules.student.entity.EduCollege;

/**
 * 学院业务接口（手写 SQL 风格，与阶段一模块同套路）。
 */
public interface EduCollegeService {

    /** 分页查询（keyword 模糊 编码/名称，默认只查未删除） */
    PageResult<EduCollege> page(EduCollegeQuery query);

    /** 按 ID 查询（不存在抛 404） */
    EduCollege findById(Long id);

    /** 历史兼容查询：含已删除，返回最近一条记录；业务解析应使用 findActiveByCode。 */
    @Deprecated
    EduCollege findByCode(String collegeCode);

    /** 按编码查询未删除学院，导入父级解析用；不存在返回 null。 */
    EduCollege findActiveByCode(String collegeCode);

    /** 新增（编码查重），返回新学院 ID */
    Long create(EduCollegeCreate dto);

    /** 编辑（collegeCode 不可改） */
    void update(Long id, EduCollegeCreate dto);

    /** 逻辑删除（deleted=1） */
    void delete(Long id);

    /** 彻底删除（仅限已软删学院：先删后清，防误删） */
    void deleteHard(Long id);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的学院管理记录 */
    PageResult<EduCollege> recycleEduCollegePage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreEduCollege(Long id);

}