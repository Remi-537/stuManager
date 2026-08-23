package com.kk.stumanager.module.student.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduMajorCreate;
import com.kk.stumanager.module.student.dto.EduMajorQuery;
import com.kk.stumanager.module.student.entity.EduMajor;
import com.kk.stumanager.module.student.mapper.EduCollegeMapper;
import com.kk.stumanager.module.student.mapper.EduMajorMapper;
import com.kk.stumanager.module.student.service.EduMajorService;
import com.kk.stumanager.module.student.vo.EduMajorVO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 专业业务实现（手写 SQL 风格）。
 *
 * 与学院模块的区别只有两点：
 * ① 新增/编辑要校验 collegeId 对应的学院存在（逻辑外键的应用层校验）；
 * ② 分页/详情返回 VO（带 JOIN 的 collegeName）。
 */
@Service
public class EduMajorServiceImpl implements EduMajorService {

    private final EduMajorMapper eduMajorMapper;
    private final EduCollegeMapper eduCollegeMapper;   // 学院存在性校验用

    public EduMajorServiceImpl(EduMajorMapper eduMajorMapper, EduCollegeMapper eduCollegeMapper) {
        this.eduMajorMapper = eduMajorMapper;
        this.eduCollegeMapper = eduCollegeMapper;
    }

    @Override
    public PageResult<EduMajorVO> page(EduMajorQuery query) {
        // TODO-1 分页三步走（照 EduCollegeServiceImpl.page）：
        //   ① pageNum/pageSize 默认 1/10
        //   ② query.setDeleted(0)
        //   ③ query.setOffset(...)
        //   ④ total = findCountByQuery + list = findByQuery（VO 列表）→ new PageResult<>(total, list)
        return null;
    }

    @Override
    public EduMajorVO findById(Long id) {
        // TODO-2: EduMajorVO vo = eduMajorMapper.findById(id);
        //       if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在: id=" + id);
        //       return vo;
        return null;
    }

    @Override
    public Long create(EduMajorCreate dto) {
        // TODO-3 新增：
        //   ① 编码查重：eduMajorMapper.findByCode(...) != null → "专业编码已存在: ..."
        //   ② 学院校验（本模块新知识点）：eduCollegeMapper.findById(dto.getCollegeId()) == null
        //        → throw new BusinessException("所属学院不存在: collegeId=" + ...)
        //   ③ new EduMajor() 逐个 set（sort/status 空→0，createTime=now()）
        //   ④ insert 后 return major.getId()
        return null;
    }

    @Override
    public void update(Long id, EduMajorCreate dto) {
        // TODO-4 编辑（基于实体改造）：
        //   ① EduMajor major = eduMajorMapper.findByIdAny(id); 若 null 或 deleted=1 → 404
        //      （注意：findById 返回 VO 不是实体，这里用 findByIdAny 拿实体改造）
        //   ② 学院校验同 create（若传了 collegeId）
        //   ③ setMajorName/setCollegeId/setSort/setStatus（majorCode 不改！）
        //   ④ eduMajorMapper.update(major)
    }

    @Override
    public void delete(Long id) {
        // TODO-5: ① findByIdAny(id) null 或已删 → 404；② eduMajorMapper.softDeleteById(id)
    }

    @Override
    public void deleteHard(Long id) {
        // TODO-6（照 EduCollegeServiceImpl.deleteHard）：
        //   ① findByIdAny → null → 404
        //   ② deleted != 1 → throw "请先删除该专业，再执行彻底删除"
        //   ③ hardDeleteById(id)
    }
}
