package com.kk.stumanager.module.student.service;

import com.baomidou.mybatisplus.spring.service.IService;   // MP 3.5.17：IService 已迁到 mybatis-plus-spring 包
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduCollegeCreate;
import com.kk.stumanager.module.student.dto.EduCollegeQuery;
import com.kk.stumanager.module.student.entity.EduCollege;

/**
 * 学院业务接口。
 *
 * extends IService 后自带 getById/list/count/save/updateById/removeById/page 等 20+ 方法；
 * 下方是带业务规则的四个方法（查重/404/编码不可改）。
 */
public interface EduCollegeService extends IService<EduCollege> {

    /** 分页查询（keyword 模糊 编码/名称） */
    PageResult<EduCollege> page(EduCollegeQuery query);

    /** 新增（编码查重），返回新学院 ID */
    Long create(EduCollegeCreate dto);

    /** 编辑（collegeCode 不可改） */
    void update(Long id, EduCollegeCreate dto);

    /** 删除（@TableLogic 自动软删） */
    void delete(Long id);
}
