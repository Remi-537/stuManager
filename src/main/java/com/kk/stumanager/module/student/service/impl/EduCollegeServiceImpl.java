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
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        query.setDeleted(0);
        query.setOffset((long)(query.getPageNum() - 1)* query.getPageSize());
        long total = eduCollegeMapper.findCountByQuery(query);
        List<EduCollege> list = eduCollegeMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public EduCollege findById(Long id) {
        // TODO-2: EduCollege college = eduCollegeMapper.findById(id);
        //       if (college == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在: id=" + id);
        //       return college;
        EduCollege college = eduCollegeMapper.findById(id);
        if (college == null){
            throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在");
        }
        return college;
    }

    @Override
    public Long create(EduCollegeCreate dto) {
        // TODO-3 新增：
        //   ① 编码查重：eduCollegeMapper.findByCode(dto.getCollegeCode()) != null
        //        → throw new BusinessException("学院编码已存在: " + dto.getCollegeCode())
        //   ② new EduCollege() 逐个 set（sort/status 空→0，createTime=now()）
        //   ③ eduCollegeMapper.insert(college); return college.getId();
        if (eduCollegeMapper.findByCode(dto.getCollegeCode()) != null){
            throw new BusinessException("学院编码已存在: " + dto.getCollegeCode());
        }
        EduCollege college = new EduCollege();
        if (dto.getSort() == null){
            college.setSort(0);
        }
        if (dto.getStatus() == null){
            college.setStatus(0);
        }
        college.setCollegeCode(dto.getCollegeCode());
        college.setCollegeName(dto.getCollegeName());
        college.setCreateTime(LocalDateTime.now());
        college.setDeleted(0);
        eduCollegeMapper.insert(college);
        return college.getId();
    }

    @Override
    public void update(Long id, EduCollegeCreate dto) {
        // TODO-4 编辑（基于实体改造）：
        //   ① EduCollege college = findById(id);   ← 404 兜底
        //   ② setCollegeName/setSort/setStatus（collegeCode 不改！）
        //   ③ eduCollegeMapper.update(college)
        EduCollege college = findById(id);
        college.setCollegeName(dto.getCollegeName());
        college.setSort(dto.getSort());
        college.setStatus(dto.getStatus());
        eduCollegeMapper.update(college);
    }

    @Override
    public void delete(Long id) {
        // TODO-5 软删除：
        //   ① findById(id) 404 兜底
        //   ② 引用保护链（作业 1）：学院下有专业时禁止删除
        //   ③ eduCollegeMapper.softDeleteById(id)   ← XML 里是 UPDATE deleted=1
        findById(id);
        if (eduCollegeMapper.countMajorByCollegeId(id) > 0) {
            throw new BusinessException("该学院下存在专业，禁止删除");
        }
        eduCollegeMapper.softDeleteById(id);
    }

    @Override
    public void deleteHard(Long id) {
        // 口径已统一（作业 2）：三模块均改为「无需先软删，直接物理删除」，风险由前端弹窗二次确认兜底
        EduCollege college = eduCollegeMapper.findByIdAny(id);
        if (college == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在: id=" + id);
        }
        // 引用保护链：同 delete，有专业禁止删
        if (eduCollegeMapper.countMajorByCollegeId(id) > 0) {
            throw new BusinessException("该学院下存在专业，禁止删除");
        }
        eduCollegeMapper.hardDeleteById(id);
    }
}
