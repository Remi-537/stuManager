package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysDictTypeCreate;
import com.kk.stumanager.modules.system.dto.SysDictTypeQuery;
import com.kk.stumanager.modules.system.entity.SysDictType;
import com.kk.stumanager.modules.system.mapper.SysDictDataMapper;
import com.kk.stumanager.modules.system.mapper.SysDictTypeMapper;
import com.kk.stumanager.modules.system.service.SysDictTypeService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 字典类型业务实现（通用 CRUD 模板的第三个实例：与用户/角色同一套路）。
 */
@Service
public class SysDictTypeServiceImpl implements SysDictTypeService {

    private final SysDictTypeMapper sysDictTypeMapper;   // 类型表读写
    private final SysDictDataMapper sysDictDataMapper;   // 数据表：删除前的关联检查用

    public SysDictTypeServiceImpl(SysDictTypeMapper sysDictTypeMapper, SysDictDataMapper sysDictDataMapper) {
        this.sysDictTypeMapper = sysDictTypeMapper;
        this.sysDictDataMapper = sysDictDataMapper;
    }

    @Override
    public PageResult<SysDictType> page(SysDictTypeQuery query) {
        // —— 分页三步走（全项目统一模板）——
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);                            // ① 页码默认 1（包装类型先判空再比较）
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);                          // ② 每页默认 10
        }
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());  // ③ LIMIT 偏移量
        long total = sysDictTypeMapper.findCountByQuery(query);    // 先数总数（分页组件要）
        List<SysDictType> list = sysDictTypeMapper.findByQuery(query);  // 再取当前页
        return new PageResult<>(total, list);                // 组装 {total, records}
    }

    @Override
    public SysDictType findById(Long id) {
        SysDictType sysDictType = sysDictTypeMapper.findById(id);
        if (sysDictType == null) {
            // 查无此人 = 业务上的 404：不返回 null 让上层猜，直接抛业务异常
            throw new BusinessException(ErrorCode.NOT_FOUND, "字典类型不存在: id=" + id);
        }
        return sysDictType;
    }

    @Override
    public Long create(SysDictTypeCreate dto) {
        // ① 编码查重：唯一索引兜底，但先给用户友好报错（数据库错误是 500 不友好）
        if (sysDictTypeMapper.findByCode(dto.getDictCode()) != null) {
            throw new BusinessException("类型编码已存在: " + dto.getDictCode());
        }
        // ② 组装实体：DTO 字段拷贝到实体
        SysDictType sysDictType = new SysDictType();
        BeanUtils.copyProperties(dto, sysDictType);
        if (sysDictType.getStatus() == null) {
            sysDictType.setStatus(0);                        // 状态默认 0（copy 之后兜底，防 NULL 入库）
        }
        sysDictType.setCreateTime(LocalDateTime.now());      // 时间 Service 层填，不依赖数据库默认值
        sysDictTypeMapper.insert(sysDictType);               // ③ 插入：useGeneratedKeys 回填 id
        return sysDictType.getId();                          // 返回回填后的主键（不是 insert 的行数）
    }

    @Override
    public void update(Long id, SysDictTypeCreate dto) {
        // ① 基于"查出来的实体"改造：未提交字段保留原值（NOT NULL 坑的标准解法）
        SysDictType sysDictType = findById(id);
        // ② 只覆盖允许修改的字段：dictCode 不进 SET（业务引用键不可变）
        if (dto.getDictName() != null) {
            sysDictType.setDictName(dto.getDictName());
        }
        if (dto.getStatus() != null) {
            sysDictType.setStatus(dto.getStatus());
        }
        if (dto.getRemark() != null) {
            sysDictType.setRemark(dto.getRemark());
        }
        sysDictTypeMapper.update(sysDictType);               // ③ 落库
    }

    @Override
    public void delete(Long id) {
        // ① 先取实体：不存在自动 404
        SysDictType sysDictType = findById(id);
        // ② 本模块精髓：删除前检查关联数据，防孤儿
        if (sysDictDataMapper.countByCode(sysDictType.getDictCode()) > 0) {
            throw new BusinessException("该类型下存在字典数据，禁止删除");
        }
        sysDictTypeMapper.deleteById(id);                    // ③ 无关联数据才允许删
    }
}
