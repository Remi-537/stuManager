package com.kk.stumanager.module.student.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;   // MP 3.5.17：ServiceImpl 已迁到 mybatis-plus-spring 包
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduCollegeCreate;
import com.kk.stumanager.module.student.dto.EduCollegeQuery;
import com.kk.stumanager.module.student.entity.EduCollege;
import com.kk.stumanager.module.student.mapper.EduCollegeMapper;
import com.kk.stumanager.module.student.service.EduCollegeService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 学院业务实现（MyBatis-Plus 版 Service）。
 *
 * 继承 ServiceImpl<Mapper, 实体> = 自带全套基础 CRUD，业务方法只需写"规则"。
 * 你的任务：实现 4 个 TODO 方法（提示全在注释里）。
 */
@Service
public class EduCollegeServiceImpl extends ServiceImpl<EduCollegeMapper, EduCollege>
        implements EduCollegeService {

    @Override
    public PageResult<EduCollege> page(EduCollegeQuery query) {
        // TODO-1 分页：
        //   ① 默认值：pageNum<1→1、pageSize<1→10（照阶段一习惯）
        //   ② Page<EduCollege> page = new Page<>(query.getPageNum(), query.getPageSize());
        //   ③ LambdaQueryWrapper<EduCollege> wrapper = new LambdaQueryWrapper<>();
        //      if (StringUtils.hasText(query.getKeyword())) {
        //          wrapper.like(EduCollege::getCollegeName, query.getKeyword())
        //                 .or()
        //                 .like(EduCollege::getCollegeCode, query.getKeyword());
        //      }
        //      wrapper.orderByAsc(EduCollege::getSort);
        //   ④ Page<EduCollege> result = this.page(page, wrapper);   ← this = IService 自带
        //   ⑤ return new PageResult<>(result.getTotal(), result.getRecords());
        return null;
    }

    @Override
    public Long create(EduCollegeCreate dto) {
        // TODO-2 新增：
        //   ① 查重（独立的 wrapper！别和分页的混用）：
        //      long cnt = this.count(new LambdaQueryWrapper<EduCollege>()
        //              .eq(EduCollege::getCollegeCode, dto.getCollegeCode()));
        //      if (cnt > 0) throw new BusinessException("学院编码已存在: " + dto.getCollegeCode());
        //   ② new EduCollege() 逐个 set（sort/status 空→0，createTime=now()）
        //   ③ this.save(entity);   ← BaseMapper.insert 的马甲（boolean 返回值）
        //   ④ return entity.getId();
        return null;
    }

    @Override
    public void update(Long id, EduCollegeCreate dto) {
        // TODO-3 编辑：
        //   ① EduCollege college = this.getById(id);  ← MP 自带查询
        //      if (college == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在: id=" + id);
        //   ② 基于实体改造：setCollegeName/setSort/setStatus（collegeCode 不改！）
        //   ③ this.updateById(college);
    }

    @Override
    public void delete(Long id) {
        // TODO-4 删除：
        //   ① this.getById(id) 404 兜底
        //   ② this.removeById(id);   ← @TableLogic：这一步被 MP 自动翻译成 UPDATE deleted=1！
        //      （验证：删完用 SQL 查 edu_college 表，deleted 变 1 而数据还在）
    }
}
