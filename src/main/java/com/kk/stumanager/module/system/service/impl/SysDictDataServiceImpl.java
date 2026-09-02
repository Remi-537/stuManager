package com.kk.stumanager.module.system.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.system.dto.SysDictDataCreate;
import com.kk.stumanager.module.system.dto.SysDictDataQuery;
import com.kk.stumanager.module.system.entity.SysDictData;
import com.kk.stumanager.module.system.mapper.SysDictDataMapper;
import com.kk.stumanager.module.system.service.SysDictDataService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 字典数据业务实现。
 *
 * 三条业务规则：
 * <ul>
 *   <li>新增：同编码下 dictValue 唯一（findByCodeAndValue 查重）；</li>
 *   <li>编辑：dictCode/dictValue 是业务引用键，不可改；</li>
 *   <li>下拉：findByDictCode 由 XML 保证 status=0 且 sort ASC。</li>
 * </ul>
 */
@Service
public class SysDictDataServiceImpl implements SysDictDataService {

    private final SysDictDataMapper sysDictDataMapper;

    public SysDictDataServiceImpl(SysDictDataMapper sysDictDataMapper) {
        this.sysDictDataMapper = sysDictDataMapper;
    }

    @Override
    public PageResult<SysDictData> page(SysDictDataQuery query) {
        // —— 分页三步走（与类型模块同模板）——
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = sysDictDataMapper.findCountByQuery(query);
        List<SysDictData> list = sysDictDataMapper.findByQuery(query);
        return new PageResult<>(total, list);
    }

    @Override
    public SysDictData findById(Long id) {
        SysDictData sysDictData = sysDictDataMapper.findById(id);
        if (sysDictData == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "字典数据不存在: id=" + id);
        }
        return sysDictData;
    }

    @Override
    public Long create(SysDictDataCreate dto) {
        // ① 查重：同一类型下"值"唯一（数据库 uk_dict_code_value 兜底 + 友好报错）
        if (sysDictDataMapper.findByCodeAndValue(dto.getDictCode(), dto.getDictValue()) != null) {
            throw new BusinessException("该类型下已存在字典值: " + dto.getDictValue());
        }
        // ② 组装实体 + 默认值
        SysDictData sysDictData = new SysDictData();
        BeanUtils.copyProperties(dto, sysDictData);
        if (sysDictData.getSort() == null) {
            sysDictData.setSort(0);                          // 排序默认 0
        }
        if (sysDictData.getStatus() == null) {
            sysDictData.setStatus(0);                        // 状态默认启用
        }
        sysDictData.setCreateTime(LocalDateTime.now());
        sysDictDataMapper.insert(sysDictData);               // ③ 插入并回填主键
        return sysDictData.getId();
    }

    @Override
    public void update(Long id, SysDictDataCreate dto) {
        // ① 基于查出的实体改造（保留未提交字段）
        SysDictData sysDictData = findById(id);
        // ② 只覆盖可改字段：dictCode/dictValue 不进 SET（业务引用键不可变）
        if (dto.getDictLabel() != null) {
            sysDictData.setDictLabel(dto.getDictLabel());
        }
        if (dto.getSort() != null) {
            sysDictData.setSort(dto.getSort());
        }
        if (dto.getStatus() != null) {
            sysDictData.setStatus(dto.getStatus());
        }
        if (dto.getRemark() != null) {
            sysDictData.setRemark(dto.getRemark());
        }
        sysDictDataMapper.update(sysDictData);               // ③ 落库
    }

    @Override
    public void delete(Long id) {
        findById(id);                                        // 不存在自动抛 404（兜底校验）
        sysDictDataMapper.deleteById(id);                    // 数据行无下游引用，直接物理删除
    }

    @Override
    public List<SysDictData> findByDictCode(String dictCode) {
        return sysDictDataMapper.findByDictCode(dictCode);   // 一行转发（下拉接口数据源）
    }
}