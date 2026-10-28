package com.kk.stumanager.modules.student.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduCollegeQuery;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 学院业务实现（手写 SQL 风格——与阶段一模块同套路，单表样板）。
 */
@Service
public class EduCollegeServiceImpl implements EduCollegeService {

    private final EduCollegeMapper eduCollegeMapper;

    public EduCollegeServiceImpl(EduCollegeMapper eduCollegeMapper) {
        this.eduCollegeMapper = eduCollegeMapper;
    }

    @Override
    public PageResult<EduCollege> page(EduCollegeQuery query) {
        // ① 分页参数兜底：页码/页大小为空或小于 1 时给默认值
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        // ② 恒定只查未删除的数据（本模块无回收站视图：Controller 传 deleted=1 也会被这里覆盖为 0）
        query.setDeleted(0);
        // ③ 算偏移量；(long) 强转防止两个 int 相乘溢出
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ④ 先查总数再查当前页：total 给前端分页条用，list 给表格用
        long total = eduCollegeMapper.findCountByQuery(query);
        List<EduCollege> list = eduCollegeMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public EduCollege findById(Long id) {
        // 单表按主键查（只查未删除），查不到返回 null
        EduCollege college = eduCollegeMapper.findById(id);
        // 查不到 → 抛业务异常，由全局异常处理器统一转成 {code:404}
        if (college == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在");
        }
        return college;
    }

    @Override
    @Deprecated
    public EduCollege findByCode(String collegeCode) {
        // 仅保留历史兼容；同码历史记录以最新 ID 确定单条结果。
        return eduCollegeMapper.findByCode(collegeCode);
    }

    @Override
    public EduCollege findActiveByCode(String collegeCode) {
        return eduCollegeMapper.findActiveByCode(collegeCode);
    }

    @Override
    @Transactional
    public Long create(EduCollegeCreate dto) {
        // 仅未删除记录占码；数据库唯一键兜住预检与插入之间的竞态。
        EduCollege conflict = eduCollegeMapper.findActiveByCode(dto.getCollegeCode());
        if (conflict != null) {
            throw codeConflict(dto.getCollegeCode(), conflict, false);
        }
        // ② 组装实体：new 一个空对象逐个 set
        EduCollege college = new EduCollege();
        // sort/status 可选字段：空→默认 0
        college.setSort(dto.getSort() == null ? 0 : dto.getSort());
        college.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        college.setCollegeCode(dto.getCollegeCode());
        college.setCollegeName(dto.getCollegeName());
        college.setCreateTime(LocalDateTime.now());   // 创建时间由后端生成
        college.setDeleted(0);                        // 新数据恒为未删除
        // ③ 落库：useGeneratedKeys 回填自增主键后返回给前端
        try {
            eduCollegeMapper.insert(college);
        } catch (DuplicateKeyException e) {
            throw codeConflict(dto.getCollegeCode(),
                    eduCollegeMapper.findActiveByCodeForShare(dto.getCollegeCode()), false);
        }
        return college.getId();
    }

    @Override
    public void update(Long id, EduCollegeCreate dto) {
        // ① 「基于查出来的实体改造」：findById 自带 404 兜底
        EduCollege college = findById(id);
        // ② 只覆盖允许修改的字段；collegeCode 是引用键，故意不 set（编辑契约：编码不可变）
        college.setCollegeName(dto.getCollegeName());
        college.setSort(dto.getSort());
        college.setStatus(dto.getStatus());
        // ③ 动态 UPDATE：XML 的 <set> 会跳过 null 字段，保持数据库原值不变
        eduCollegeMapper.update(college);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // ① findById 自带 404 兜底（不存在或已软删都会拦截）
        findById(id);
        // ② 引用保护链：学院下存在未删除的专业时拒绝，并把名单提示给用户（防孤儿数据）
        List<String> majorNames = eduCollegeMapper.findMajorNamesByCollegeId(id);
        if (!majorNames.isEmpty()) {
            throw new BusinessException("该学院下存在 " + majorNames.size() + " 个专业："
                    + preview(majorNames) + "，请先删除或转移这些专业");
        }
        // ③ 软删只是 UPDATE deleted=1，数据还在库里（可恢复，符合审计要求）
        eduCollegeMapper.softDeleteById(id);
    }

    @Override
    @Transactional
    public void deleteHard(Long id) {
        // ① 用 findByIdAny（不过滤 deleted）：无论是否软删，都允许直接彻底删除
        EduCollege college = eduCollegeMapper.findByIdAny(id);
        if (college == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学院不存在: id=" + id);
        }
        // ② 引用保护链：外键 edu_major.college_id 为 RESTRICT，已软删专业同样占位
        List<String> majorNames = eduCollegeMapper.findMajorNamesByCollegeIdAny(id);
        if (!majorNames.isEmpty()) {
            throw new BusinessException("该学院下存在 " + majorNames.size() + " 个专业（含已删除）："
                    + preview(majorNames) + "，请先在回收站彻底删除这些专业");
        }
        // ③ 物理 DELETE，不可恢复；口径与专业/班级统一：前端弹窗二次确认兜底
        eduCollegeMapper.hardDeleteById(id);
    }

    /** 名单预览：最多显示 5 个名称，超出部分用「等」省略 */
    private static String preview(List<String> names) {
        String joined = names.stream().limit(5).collect(Collectors.joining("、"));
        return names.size() > 5 ? joined + " 等" : joined;
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<EduCollege> recycleEduCollegePage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = eduCollegeMapper.countRecycle();
        List<EduCollege> records = eduCollegeMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreEduCollege(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        EduCollege record = eduCollegeMapper.findByIdAny(id);
        if (record == null || !Integer.valueOf(1).equals(record.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        EduCollege conflict = eduCollegeMapper.findActiveByCode(record.getCollegeCode());
        if (conflict != null) {
            throw codeConflict(record.getCollegeCode(), conflict, true);
        }
        // CAS 与唯一键都必须成功；并发新建或恢复占码也返回业务 400。
        try {
            if (eduCollegeMapper.restoreById(id) == 0) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
            }
        } catch (DuplicateKeyException e) {
            throw codeConflict(record.getCollegeCode(),
                    eduCollegeMapper.findActiveByCodeForShare(record.getCollegeCode()), true);
        }
    }


    /** 冲突提示包含占用者；极端并发下占用者已消失时提示刷新重试。 */
    private BusinessException codeConflict(String code, EduCollege conflict, boolean restoring) {
        String owner = conflict == null ? "其他学院" : "学院「" + conflict.getCollegeName()
                + "」(id=" + conflict.getId() + ")";
        String message = "编码 " + code + " 已被" + owner + "占用";
        message += restoring ? "，请先删除占用记录再恢复，或保留新记录" : "，请更换编码或刷新后重试";
        return new BusinessException(ErrorCode.BAD_REQUEST, message);
    }

}
