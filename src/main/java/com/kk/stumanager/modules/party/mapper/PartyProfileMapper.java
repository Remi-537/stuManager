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
     * 某学生某类型的未删档案（双档案并存后，所有"有没有入党流程/团员身份"判断的唯一入口）。
     * uk_student_type(student_id, profile_type) 保证最多一行。
     */
    PartyProfile findByStudentAndType(@Param("studentId") Long studentId, @Param("profileType") Integer profileType);

    /**
     * F2/M-09 复活式重建入口：不限删除状态查 (studentId, profileType)。
     * 活跃唯一键已允许软删后新建；这里仍查软删行，命中时用 restore 复用旧 id 及其发展材料。
     */
    PartyProfile findByStudentAndTypeAny(@Param("studentId") Long studentId, @Param("profileType") Integer profileType);

    /** 某教师账号某类型的未删档案（批量导入判重用；教师档案无 student_id）。 */
    PartyProfile findByUserAndType(@Param("userId") Long userId, @Param("profileType") Integer profileType);

    /** 某教师账号某类型档案，不限删除状态（导入预检识别软删档案用）。 */
    PartyProfile findByUserAndTypeAny(@Param("userId") Long userId, @Param("profileType") Integer profileType);

    /**
     * 软删档案复活（F2/M-09）：deleted=0 并覆盖身份/支部/备注，id/student_id/profile_type 不变。
     * 与回收站 restoreById 的区别：这是业务侧"软删后重新申请"的复用重建，不是管理员恢复操作。
     */
    int restore(@Param("id") Long id,
                @Param("personType") Integer personType,
                @Param("branchName") String branchName,
                @Param("remark") String remark);


    /** 已存在的支部名称去重列表（建档时下拉选择支部） */
    List<String> findDistinctBranches();

    /** 编辑档案（身份/支部/日期/备注；整改 17） */
    int update(PartyProfile profile);

    /** 逻辑删除（整改 17） */
    int softDelete(Long id);

    /** 彻底删除（整改 17） */
    int hardDelete(Long id);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<PartyProfile> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

}