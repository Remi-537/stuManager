package com.kk.stumanager.module.student.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.EduClassCreate;
import com.kk.stumanager.module.student.dto.EduClassQuery;
import com.kk.stumanager.module.student.entity.EduClass;
import com.kk.stumanager.module.student.entity.EduMajor;
import com.kk.stumanager.module.student.mapper.EduClassMapper;
import com.kk.stumanager.module.student.mapper.EduCollegeMapper;
import com.kk.stumanager.module.student.mapper.EduMajorMapper;
import com.kk.stumanager.module.student.service.EduClassService;
import com.kk.stumanager.module.student.vo.EduClassVO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 班级业务实现（手写 SQL 风格）。
 *
 * 与专业模块的区别有两点（本课新知识点）：
 * ① 班级同时挂学院+专业——create/update 要做「一致性校验」：专业必须属于所选学院；
 * ② 分页/详情返回 VO，带三表 JOIN 的 collegeName + majorName。
 */
@Service
public class EduClassServiceImpl implements EduClassService {

    private final EduClassMapper eduClassMapper;
    private final EduCollegeMapper eduCollegeMapper;   // 学院存在性校验
    private final EduMajorMapper eduMajorMapper;       // 专业存在性 + 一致性校验

    public EduClassServiceImpl(EduClassMapper eduClassMapper,
                               EduCollegeMapper eduCollegeMapper,
                               EduMajorMapper eduMajorMapper) {
        this.eduClassMapper = eduClassMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
    }

    @Override
    public PageResult<EduClassVO> page(EduClassQuery query) {
        // TODO-1 分页三步走（照 EduMajorServiceImpl.page）：
        //   ① pageNum/pageSize 空或 <1 时兜底 1/10
        //   ② query.setDeleted(0)（默认只查未删除）
        //   ③ query.setOffset((long)(pageNum-1)*pageSize)
        //   ④ long total = eduClassMapper.findCountByQuery(query);
        //      List<EduClassVO> list = eduClassMapper.findByQuery(query);
        //      return new PageResult<>(total, list);
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        query.setDeleted(0);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = eduClassMapper.findCountByQuery(query);
        List<EduClassVO> list = eduClassMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public EduClassVO findById(Long id) {
        // TODO-2: EduClassVO vo = eduClassMapper.findById(id);
        //       if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        //       return vo;
        EduClassVO vo = eduClassMapper.findById(id);
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        return vo;
    }

    @Override
    public Long create(EduClassCreate dto) {
        // TODO-3 新增（四步校验 + 组装，①②照抄专业模块，③④是本课新知识点）：
        //   ① 编码查重：eduClassMapper.findByCode(dto.getClassCode()) != null
        //        → throw new BusinessException("班级编码已存在: " + dto.getClassCode())
        //   ② 学院存在：eduCollegeMapper.findById(dto.getCollegeId()) == null
        //        → throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId())
        //   ③ 专业存在：EduMajor major = eduMajorMapper.findByIdAny(dto.getMajorId());
        //        if (major == null) throw new BusinessException("所属专业不存在: majorId=" + dto.getMajorId());
        //   ④ ★一致性校验：if (!major.getCollegeId().equals(dto.getCollegeId()))
        //        → throw new BusinessException("所选专业不属于该学院");
        //        为什么：college_id 与 major_id 是两份数据，数据库不会帮我们保证它们匹配，
        //        不加这一行就可能出现「软件工程(信息学院) + 外国语学院」的错误组合。
        //   ⑤ new EduClass() 逐个 set（sort/status 空→0，createTime=now()）
        //   ⑥ eduClassMapper.insert(eduClass); return eduClass.getId();
        if (eduClassMapper.findByCode(dto.getClassCode()) != null) {
            throw new BusinessException("班级编码已存在: " + dto.getClassCode());
        }
        if (eduCollegeMapper.findById(dto.getCollegeId()) == null) {
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        EduMajor major = eduMajorMapper.findByIdAny(dto.getMajorId());
        if (major == null) {
            throw new BusinessException("所属专业不存在: majorId=" + dto.getMajorId());
        }
        // ★ 一致性校验：Long 类型比较必须用 equals，不能用 ==（== 比的是对象地址，见下方教学注释）
        if (!major.getCollegeId().equals(dto.getCollegeId())) {
            throw new BusinessException("所选专业不属于该学院");
        }
        EduClass eduClass = new EduClass();
        eduClass.setClassCode(dto.getClassCode());
        eduClass.setClassName(dto.getClassName());
        eduClass.setGrade(dto.getGrade());
        eduClass.setCollegeId(dto.getCollegeId());
        eduClass.setMajorId(dto.getMajorId());
        eduClass.setSort(dto.getSort() == null ? 0 : dto.getSort());
        eduClass.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        eduClass.setCreateTime(LocalDateTime.now());
        eduClassMapper.insert(eduClass);
        return eduClass.getId();
    }

    @Override
    public void update(Long id, EduClassCreate dto) {
        // TODO-4 编辑（基于实体改造 + 同样的存在性/一致性校验）：
        //   ① EduClass eduClass = eduClassMapper.findByIdAny(id);
        //      若 null 或 deleted=1 → throw 404
        //   ② 学院/专业存在性 + 一致性校验，同 TODO-3 的 ②③④
        //   ③ setClassName/setGrade/setCollegeId/setMajorId/setSort/setStatus（classCode 不改！）
        //   ④ eduClassMapper.update(eduClass)
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null || eduClass.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        if (eduCollegeMapper.findById(dto.getCollegeId()) == null) {
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        EduMajor major = eduMajorMapper.findByIdAny(dto.getMajorId());
        if (major == null) {
            throw new BusinessException("所属专业不存在: majorId=" + dto.getMajorId());
        }
        if (!major.getCollegeId().equals(dto.getCollegeId())) {
            throw new BusinessException("所选专业不属于该学院");
        }
        eduClass.setClassName(dto.getClassName());
        eduClass.setGrade(dto.getGrade());
        eduClass.setCollegeId(dto.getCollegeId());
        eduClass.setMajorId(dto.getMajorId());
        eduClass.setSort(dto.getSort());
        eduClass.setStatus(dto.getStatus());
        eduClassMapper.update(eduClass);
    }

    @Override
    public void delete(Long id) {
        // TODO-5 软删除（照专业模块）：
        //   ① findByIdAny(id) 为 null 或已删 → 404
        //   ② eduClassMapper.softDeleteById(id)   ← XML 里是 UPDATE deleted=1
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null || eduClass.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        eduClassMapper.softDeleteById(id);
    }

    @Override
    public void deleteHard(Long id) {
        // TODO-6 彻底删除。三模块已统一口径 B（直接物理删除，前端弹窗二次确认兜底）：
        //   ① findByIdAny → null → 404
        //   ② hardDeleteById(id)
        EduClass eduClass = eduClassMapper.findByIdAny(id);
        if (eduClass == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "班级不存在: id=" + id);
        }
        eduClassMapper.hardDeleteById(id);
    }
}
