package com.kk.stumanager.modules.student.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.dto.EduMajorQuery;
import com.kk.stumanager.modules.student.entity.EduMajor;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.service.EduMajorService;
import com.kk.stumanager.modules.student.vo.EduMajorVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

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
    private final EduClassMapper eduClassMapper;       // 跨院移动时联动其下班级（评审修复）

    public EduMajorServiceImpl(EduMajorMapper eduMajorMapper, EduCollegeMapper eduCollegeMapper,
                               EduClassMapper eduClassMapper) {
        this.eduMajorMapper = eduMajorMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduClassMapper = eduClassMapper;
    }

    @Override
    public PageResult<EduMajorVO> page(EduMajorQuery query) {
        // ① 分页参数兜底：页码/页大小为空或小于 1 时给默认值
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        // ② 默认只查未删除的数据
        query.setDeleted(0);
        // ③ 算偏移量；(long) 强转防止两个 int 相乘溢出
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ④ 先查总数再查当前页（VO 列表，XML 里 LEFT JOIN 带出 collegeName）
        long total = eduMajorMapper.findCountByQuery(query);
        List<EduMajorVO> list = eduMajorMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public EduMajorVO findById(Long id) {
        // XML 里是 JOIN 学院名后按主键查（只查未删除），查不到返回 null
        EduMajorVO vo = eduMajorMapper.findById(id);
        // 查不到 → 抛业务异常，由全局异常处理器统一转成 {code:404}
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在: id=" + id);
        return vo;
    }

    @Override
    @Transactional
    public Long create(EduMajorCreate dto) {
        // 仅未删除记录占码；数据库唯一键兜住预检与插入之间的竞态。
        EduMajor conflict = eduMajorMapper.findActiveByCode(dto.getMajorCode());
        if (conflict != null) {
            throw codeConflict(dto.getMajorCode(), conflict, false);
        }
        // ② 学院存在性校验（逻辑外键的应用层校验）
        if (eduCollegeMapper.findById(dto.getCollegeId()) == null) {
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        // ③ 组装实体：new 一个空对象逐个 set
        EduMajor major = new EduMajor();
        // sort/status 可选字段：空→默认 0，非空→取入参（避免实体字段漏赋值后插 NULL）
        major.setSort(dto.getSort() == null ? 0 : dto.getSort());
        major.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        major.setCollegeId(dto.getCollegeId());
        major.setMajorCode(dto.getMajorCode());
        major.setMajorName(dto.getMajorName());
        major.setCreateTime(LocalDateTime.now());   // 创建时间由后端生成
        // ④ 落库：useGeneratedKeys 回填自增主键后返回给前端
        try {
            eduMajorMapper.insert(major);
        } catch (DuplicateKeyException e) {
            throw codeConflict(dto.getMajorCode(),
                    eduMajorMapper.findActiveByCodeForShare(dto.getMajorCode()), false);
        }
        return major.getId();
    }

    @Override
    @Transactional
    public void update(Long id, EduMajorCreate dto) {
        // ① 「基于查出来的实体改造」：findByIdAny 不过滤 deleted，能看见已软删的行
        EduMajor major = eduMajorMapper.findByIdAny(id);
        // 不存在或已软删 → 404
        if (major == null || major.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在");
        }
        // ② 学院存在性校验同 create（若传了 collegeId 调整院系，目标学院必须存在）
        if (eduCollegeMapper.findById(dto.getCollegeId()) == null) {
            throw new BusinessException("所属学院不存在: collegeId=" + dto.getCollegeId());
        }
        Long oldCollegeId = major.getCollegeId();   // 记住旧学院，判断是否跨院移动
        // ③ 只覆盖允许修改的字段；majorCode 是引用键，故意不 set（编辑契约：编码不可变）
        major.setMajorName(dto.getMajorName());
        major.setCollegeId(dto.getCollegeId());
        major.setSort(dto.getSort());
        major.setStatus(dto.getStatus());
        // ④ 动态 UPDATE：XML 的 <set> 会跳过 null 字段，保持数据库原值不变
        eduMajorMapper.update(major);
        // ⑤ 跨院联动（评审修复）：专业换学院时，其下班级的 college_id 必须同步，
        //    否则班级「所属学院」与专业「所属学院」失配（列表按旧院过滤、详情却显示新专业）
        if (oldCollegeId != null && !oldCollegeId.equals(dto.getCollegeId())) {
            eduClassMapper.updateCollegeIdByMajorId(id, dto.getCollegeId());
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // ① 软删前先确认行存在且未被删
        EduMajor major = eduMajorMapper.findByIdAny(id);
        if (major == null || major.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "资源不存在");
        }
        // ② 引用保护链：专业下存在未删除的班级时拒绝，并把名单提示给用户（防孤儿数据）
        List<String> classNames = eduMajorMapper.findClassNamesByMajorId(id);
        if (!classNames.isEmpty()) {
            throw new BusinessException("该专业下存在 " + classNames.size() + " 个班级："
                    + preview(classNames) + "，请先删除或转移这些班级");
        }
        // ③ 软删只是 UPDATE deleted=1，数据还在库里
        eduMajorMapper.softDeleteById(id);
    }

    @Override
    @Transactional
    public void deleteHard(Long id) {
        // ① 用 findByIdAny（不过滤 deleted）：无论是否软删，都允许直接彻底删除
        EduMajor major = eduMajorMapper.findByIdAny(id);
        if (major == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "专业不存在: id=" + id);
        }
        // ② 引用保护链：外键 edu_class.major_id 为 RESTRICT，已软删班级同样占位
        List<String> classNames = eduMajorMapper.findClassNamesByMajorIdAny(id);
        if (!classNames.isEmpty()) {
            throw new BusinessException("该专业下存在 " + classNames.size() + " 个班级（含已删除）："
                    + preview(classNames) + "，请先在回收站彻底删除这些班级");
        }
        // ③ 物理 DELETE，不可恢复（无需先软删；风险由前端弹窗二次确认兜底）
        eduMajorMapper.hardDeleteById(id);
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
    public PageResult<EduMajor> recycleEduMajorPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = eduMajorMapper.countRecycle();
        List<EduMajor> records = eduMajorMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreEduMajor(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        EduMajor record = eduMajorMapper.findByIdAny(id);
        if (record == null || !Integer.valueOf(1).equals(record.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        EduMajor conflict = eduMajorMapper.findActiveByCode(record.getMajorCode());
        if (conflict != null) {
            throw codeConflict(record.getMajorCode(), conflict, true);
        }
        // CAS 与唯一键都必须成功；并发新建或恢复占码也返回业务 400。
        try {
            if (eduMajorMapper.restoreById(id) == 0) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
            }
        } catch (DuplicateKeyException e) {
            throw codeConflict(record.getMajorCode(),
                    eduMajorMapper.findActiveByCodeForShare(record.getMajorCode()), true);
        }
    }


    /** 冲突提示包含占用者；极端并发下占用者已消失时提示刷新重试。 */
    private BusinessException codeConflict(String code, EduMajor conflict, boolean restoring) {
        String owner = conflict == null ? "其他专业" : "专业「" + conflict.getMajorName()
                + "」(id=" + conflict.getId() + ")";
        String message = "编码 " + code + " 已被" + owner + "占用";
        message += restoring ? "，请先删除占用记录再恢复，或保留新记录" : "，请更换编码或刷新后重试";
        return new BusinessException(ErrorCode.BAD_REQUEST, message);
    }

}
