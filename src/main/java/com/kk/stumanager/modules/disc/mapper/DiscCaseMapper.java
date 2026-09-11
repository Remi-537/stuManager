package com.kk.stumanager.modules.disc.mapper;

import com.kk.stumanager.modules.disc.dto.DiscCaseQuery;
import com.kk.stumanager.modules.disc.entity.DiscCase;
import com.kk.stumanager.modules.disc.vo.DiscCaseVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 违纪事件数据访问层（手写 SQL）。SQL 在 resources/mapper/disc/DiscCaseMapper.xml。
 *
 * 【知识点①】@Mapper 接口 + 动态代理（第 4 课知识点，本模块标准动作）：
 *   接口没有实现类，MyBatis 运行时用 JDK 动态代理生成实现并注册成 Spring Bean，
 *   构造器注入照常用。这就是"面向接口编程"在持久层的落地。
 *
 * 【知识点②】查询返回 VO 而非实体（联表字段装不进实体）：
 *   分页/详情需要学生名、班级名、登记人名、决定信息 → 返回 DiscCaseVO；
 *   findByIdAny 返回实体（校验用，只要实体自己字段）。
 */
@Mapper
public interface DiscCaseMapper {

    /** 新增事件（useGeneratedKeys 回填主键） */
    int insert(DiscCase discCase);

    /** 分页查询（三表 JOIN + 决定 LEFT JOIN + 数据权限范围条件） */
    List<DiscCaseVO> findByQuery(DiscCaseQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(DiscCaseQuery query);

    /** 按主键查询（联表，只查未删除） */
    DiscCaseVO findById(Long id);

    /** 不限删除状态查询（决定前校验事件存在性用） */
    DiscCase findByIdAny(Long id);

    /** 改事件状态（0待处理 → 1已处分） */
    int updateStatus(Long id, Integer status);

    /**
     * 改事件状态 CAS（第 36 课）：只有当前状态等于 fromStatus 才生效。
     *
     * @return 影响行数；0 = 已被并发处理（两个书记同时作出处分决定时只有一方成功）
     */
    int updateStatusIf(Long id, Integer fromStatus, Integer toStatus);
}
