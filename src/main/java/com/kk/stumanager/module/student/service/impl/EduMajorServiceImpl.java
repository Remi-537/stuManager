package com.kk.stumanager.module.student.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduMajorCreate;
import com.kk.stumanager.module.student.dto.EduMajorQuery;
import com.kk.stumanager.module.student.entity.EduCollege;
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
        if (query.getPageNum() == null || query.getPageNum() < 1 ){
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1){
            query.setPageSize(10);
        }
        query.setDeleted(0);
        query.setOffset(((long) (query.getPageNum() - 1) * query.getPageSize()));

        long total = eduMajorMapper.findCountByQuery(query);
        List<EduMajorVO> list = eduMajorMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public EduMajorVO findById(Long id) {
        // TODO-2: EduMajorVO vo = eduMajorMapper.findById(id);
        //       if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在: id=" + id);
        //       return vo;
        EduMajorVO vo = eduMajorMapper.findById(id);
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在: id=" + id);
        return vo;
    }

    @Override
    public Long create(EduMajorCreate dto) {
        // TODO-3 新增：
        //   ① 编码查重：eduMajorMapper.findByCode(...) != null → "专业编码已存在: ..."
        //   ② 学院校验（本模块新知识点）：eduCollegeMapper.findById(dto.getCollegeId()) == null
        //        → throw new BusinessException("所属学院不存在: collegeId=" + ...)
        //   ③ new EduMajor() 逐个 set（sort/status 空→0，createTime=now()）
        //   ④ insert 后 return major.getId()
        if (eduMajorMapper.findByCode(dto.getMajorCode()) != null){
            throw new BusinessException("专业已存在: " + dto.getMajorCode());
        }
        if(eduCollegeMapper.findById(dto.getCollegeId()) == null){
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        EduMajor major = new EduMajor();
        // sort/status：空→默认 0，非空→取入参（避免实体字段漏赋值后插 NULL）
        major.setSort(dto.getSort() == null ? 0 : dto.getSort());
        major.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        major.setCollegeId(dto.getCollegeId());
        major.setMajorCode(dto.getMajorCode());
        major.setMajorName(dto.getMajorName());
        major.setCreateTime(LocalDateTime.now());
        eduMajorMapper.insert(major);
        return major.getId();
    }

    @Override
    public void update(Long id, EduMajorCreate dto) {
        // TODO-4 编辑（基于实体改造）：
        //   ① EduMajor major = eduMajorMapper.findByIdAny(id); 若 null 或 deleted=1 → 404
        //      （注意：findById 返回 VO 不是实体，这里用 findByIdAny 拿实体改造）
        //   ② 学院校验同 create（若传了 collegeId）
        //   ③ setMajorName/setCollegeId/setSort/setStatus（majorCode 不改！）
        //   ④ eduMajorMapper.update(major)
        EduMajor major = eduMajorMapper.findByIdAny(id);
        if (major == null || major.getDeleted() == 1){
            throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在");
        }
        if(eduCollegeMapper.findById(dto.getCollegeId()) == null){
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        major.setMajorName(dto.getMajorName());
        major.setCollegeId(dto.getCollegeId());
        major.setSort(dto.getSort());
        major.setStatus(dto.getStatus());
        eduMajorMapper.update(major);
    }

    @Override
    public void delete(Long id) {
        // TODO-5: ① findByIdAny(id) null 或已删 → 404；② eduMajorMapper.softDeleteById(id)
        EduMajor major = eduMajorMapper.findByIdAny(id);
        if (major == null || major.getDeleted() == 1){
            throw new BusinessException(ErrorCode.NOT_FOUND, "资源不存在");
        }
        // 引用保护链（作业 1）：专业下有班级时禁止删除，防孤儿数据
        if (eduMajorMapper.countClassByMajorId(id) > 0) {
            throw new BusinessException("该专业下存在班级，禁止删除");
        }
        eduMajorMapper.softDeleteById(id);
    }

    @Override
    public void deleteHard(Long id) {
        // TODO-6（照 EduCollegeServiceImpl.deleteHard）：
        //   ① findByIdAny → null → 404
        //   ② hardDeleteById(id)
        // ① 用 findByIdAny（不过滤 deleted）：无论是否软删，都允许直接彻底删除
        EduMajor major = eduMajorMapper.findByIdAny(id);
        if (major == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在: id=" + id);
        }
        // 引用保护链：同 delete，有班级禁止删
        if (eduMajorMapper.countClassByMajorId(id) > 0) {
            throw new BusinessException("该专业下存在班级，禁止删除");
        }
        // ② 物理删除（无需先软删；风险由前端弹窗二次确认兜底）
        eduMajorMapper.hardDeleteById(id);
    }
}
