package com.kk.stumanager.module.student.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduCollegeCreate;
import com.kk.stumanager.module.student.dto.EduCollegeQuery;
import com.kk.stumanager.module.student.entity.EduCollege;
import com.kk.stumanager.module.student.mapper.EduCollegeMapper;
import com.kk.stumanager.module.student.service.EduCollegeService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 学院业务实现（手写 SQL 风格——与阶段一模块同套路）。
 *
 * 你的任务：实现 5 个方法（TODO-1~5），照抄 SysConfigServiceImpl / SysDictTypeServiceImpl。
 */
@Service
public class EduCollegeServiceImpl implements EduCollegeService {

    private final EduCollegeMapper eduCollegeMapper;

    public EduCollegeServiceImpl(EduCollegeMapper eduCollegeMapper) {
        this.eduCollegeMapper = eduCollegeMapper;
    }

    @Override
    public PageResult<EduCollege> page(EduCollegeQuery query) {
        // TODO-1 分页三步走：
        //   ① 默认值：pageNum<1→1、pageSize<1→10
        //   ② query.setDeleted(0)（默认只查未删除；回收站视图显式传 1）
        //   ③ query.setOffset((long)(pageNum-1)*pageSize)
        //   ④ long total = eduCollegeMapper.findCountByQuery(query);
        //      List<EduCollege> list = eduCollegeMapper.findByQuery(query);
        //      return new PageResult<>(total, list);
        return null;
    }

    @Override
    public EduCollege findById(Long id) {
        // TODO-2: EduCollege college = eduCollegeMapper.findById(id);
        //       if (college == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在: id=" + id);
        //       return college;
        return null;
    }

    @Override
    public Long create(EduCollegeCreate dto) {
        // TODO-3 新增：
        //   ① 编码查重：eduCollegeMapper.findByCode(dto.getCollegeCode()) != null
        //        → throw new BusinessException("学院编码已存在: " + dto.getCollegeCode())
        //   ② new EduCollege() 逐个 set（sort/status 空→0，createTime=now()）
        //   ③ eduCollegeMapper.insert(college); return college.getId();
        return null;
    }

    @Override
    public void update(Long id, EduCollegeCreate dto) {
        // TODO-4 编辑（基于实体改造）：
        //   ① EduCollege college = findById(id);   ← 404 兜底
        //   ② setCollegeName/setSort/setStatus（collegeCode 不改！）
        //   ③ eduCollegeMapper.update(college)
    }

    @Override
    public void delete(Long id) {
        // TODO-5 软删除：
        //   ① findById(id) 404 兜底
        //   ② eduCollegeMapper.softDeleteById(id)   ← XML 里是 UPDATE deleted=1
    }
}
