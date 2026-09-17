package com.kk.stumanager.modules.party.mapper;

import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 档案数据访问层（手写 SQL）。SQL 在 resources/mapper/party/PartyProfileMapper.xml。
 * 方法名与 XML 语句 id 一一对应（MyBatis 靠 namespace+id 绑定）。
 */
@Mapper
public interface PartyProfileMapper {

    /** 新增档案（XML 里 useGeneratedKeys 回填主键） */
    int insert(PartyProfile profile);

    /** 分页查询：JOIN 学生/班级 + LEFT JOIN 进行中的流程行，返回 VO */
    List<PartyProfileVO> findByQuery(PartyProfileQuery query);

    /** 同条件总数 */
    long findCountByQuery(PartyProfileQuery query);

    /** 不限删除状态查询（建档去重/推进前校验用） */
    PartyProfile findByIdAny(Long id);

    /** 单档案详情（与分页同构的联表查询；"我的团员"卡片等单条回显用，软删查不到） */
    PartyProfileVO findVOById(@Param("id") Long id);

    /**
     * 某学生某类型的未删档案（第 49 课双档案并存后，所有"有没有入党流程/团员身份"判断的唯一入口）。
     * uk_student_type(student_id, profile_type) 保证最多一行。
     */
    PartyProfile findByStudentAndType(@Param("studentId") Long studentId, @Param("profileType") Integer profileType);

    /** 一批学生的某类型未删档案（分页列表"是否团员"批量判定，防 N+1） */
    List<PartyProfile> findByStudentIdsAndType(@Param("studentIds") List<Long> studentIds,
                                                @Param("profileType") Integer profileType);

    /** 已存在的支部名称去重列表（第 29 课：建档时下拉选择支部） */
    List<String> findDistinctBranches();

    /** 编辑档案（身份/支部/日期/备注；第 29 课整改 17） */
    int update(PartyProfile profile);

    /** 软删除（第 29 课整改 17） */
    int softDelete(Long id);

    /** 彻底删除（第 29 课整改 17） */
    int hardDelete(Long id);
}
