package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysConfigCreate;
import com.kk.stumanager.modules.system.dto.SysConfigQuery;
import com.kk.stumanager.modules.system.entity.SysConfig;
import com.kk.stumanager.modules.system.mapper.SysConfigMapper;
import com.kk.stumanager.modules.system.service.SysConfigService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统参数业务实现。
 *
 * 行级注释风格：每个关键步骤都说明"为什么"。
 */
@Service
public class SysConfigServiceImpl implements SysConfigService {

    private final SysConfigMapper sysConfigMapper;

    // 构造器注入：依赖字段 + 构造器引用，Spring 自动装配（唯一推荐的注入方式）
    public SysConfigServiceImpl(SysConfigMapper sysConfigMapper) {
        this.sysConfigMapper = sysConfigMapper;
    }

    @Override
    public PageResult<SysConfig> page(SysConfigQuery query) {
        // —— 分页三步走（全项目统一模板）——
        // ① 默认值：前端没传页码/页大小就用 1 / 10（包装类型可为 null，必须判空再拆箱）
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2，整改 #15）
        // ② 偏移量：MySQL LIMIT 的 offset = (页码-1) * 每页条数（long 防乘法溢出）
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ③ 先数总数，再取当前页（两个 SQL 条件必须一致——XML 里已保证）
        long total = sysConfigMapper.findCountByQuery(query);
        List<SysConfig> list = sysConfigMapper.findByQuery(query);
        // ④ 组装分页结果：total 给前端分页条，records 只带当前页
        return new PageResult<>(total, list);
    }

    @Override
    public SysConfig findById(Long id) {
        // 查不到 = 没这个参数 = 业务语义上的"不存在"，必须抛 404（不能返回 null 让上层猜）
        SysConfig config = sysConfigMapper.findById(id);
        if (config == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "系统参数不存在: id=" + id);
        }
        return config;
    }

    @Override
    public SysConfig findByKey(String configKey) {
        // 公开读取接口用：查不到返回 null 即可（调用方自行判断，这里不抛异常）
        return sysConfigMapper.findByKey(configKey);
    }

    @Override
    public Long create(SysConfigCreate dto) {
        // ① 键查重：唯一索引 uk_config_key 兜底，但先给用户友好报错（数据库报错=500 不友好）
        if (sysConfigMapper.findByKey(dto.getConfigKey()) != null) {
            throw new BusinessException("参数键已存在: " + dto.getConfigKey());
        }
        // ② 组装实体：入参 -> 实体（BeanUtils 同名拷贝最省事；需微调的不用它）
        SysConfig config = new SysConfig();
        config.setConfigKey(dto.getConfigKey());
        config.setConfigValue(dto.getConfigValue());
        config.setRemark(dto.getRemark());
        config.setCreateTime(LocalDateTime.now());   // 时间在 Service 层填，不依赖数据库 DEFAULT
        // ③ 插入：useGeneratedKeys 把自增主键回填到 config.id
        sysConfigMapper.insert(config);
        return config.getId();   // 返回的是回填后的主键，不是 insert 的行数！
    }

    @Override
    public void update(Long id, SysConfigCreate dto) {
        // ① 基于"查出来的实体"改造：保证未提交字段保留原值（NOT NULL 坑的解法）
        SysConfig config = findById(id);
        // ② 只覆盖可更新字段：configKey 不可改（它是被引用的键，改了=断引用）
        //    configValue 允许改（参数值就是给改的——这就是"改配置不发版"）
        config.setConfigValue(dto.getConfigValue());
        config.setRemark(dto.getRemark());
        // ③ 更新：XML 的 SET 里同样没有 config_key（双保险）
        sysConfigMapper.update(config);
    }

    @Override
    public void delete(Long id) {
        // 参数删除没有下游引用，但依然先 findById 兜底（不存在的 ID = 404 而不是静默成功）
        findById(id);
        sysConfigMapper.deleteById(id);
    }
}