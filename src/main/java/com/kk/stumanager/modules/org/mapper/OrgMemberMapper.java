package com.kk.stumanager.modules.org.mapper;

import com.kk.stumanager.modules.org.dto.OrgMemberQuery;
import com.kk.stumanager.modules.org.entity.OrgMember;
import com.kk.stumanager.modules.org.vo.MyOrgVO;
import com.kk.stumanager.modules.org.vo.OrgMemberVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 组织成员 Mapper（org_member）。
 *
 * XML：resources/mapper/org/OrgMemberMapper.xml。
 * findManagedUnitIds 是"本组织数据范围"的来源（正职/副职/团委副书记 → 组织 ID 集合）。
 */
@Mapper
public interface OrgMemberMapper {

    /** 新增（useGeneratedKeys 回填 id） */
    int insert(OrgMember member);

    /** 编辑（身份/状态/退出日期/备注） */
    int update(OrgMember member);

    /** 逻辑删除 */
    int softDeleteById(@Param("id") Long id);

    /** 按主键查实体（含已删除行，Service 自行判断） */
    OrgMember findByIdAny(@Param("id") Long id);

    /** 成员分页（联学生档案/班级/登录账号带出姓名学号班级） */
    List<OrgMemberVO> findByQuery(OrgMemberQuery query);

    /** 成员分页计数（与 findByQuery 共用 where 片段） */
    long findCountByQuery(OrgMemberQuery query);

    /** 组织在册人数 */
    int countActiveByUnit(@Param("unitId") Long unitId);

    /** 某学生在某组织的在册成员行（无则 null；重复入社校验用） */
    OrgMember findActiveByUnitAndStudent(@Param("unitId") Long unitId, @Param("studentId") Long studentId);

    /** 任意状态的成员行（含已退出/已软删）：重新入册时复籍复用，避免撞无条件唯一键 uk_unit_student */
    OrgMember findByUnitAndStudent(@Param("unitId") Long unitId, @Param("studentId") Long studentId);

    /** 复籍：把已退出/已软删的行重新置为在册（换身份、刷新加入日期、清空退出日期） */
    int revive(OrgMember member);

    /** 我的组织（在册身份 + 组织信息 + 学院名 + 在册人数） */
    List<MyOrgVO> findByStudent(@Param("studentId") Long studentId);

    /** 我任指定身份的组织 ID 集合（数据范围来源；调用方保证空结果落 [-1]） */
    List<Long> findManagedUnitIds(@Param("studentId") Long studentId, @Param("roles") List<Integer> roles);

    /** 解散：该组织全部在册成员置退出（status=2 + quit_date=今天），返回受影响行数 */
    int dissolveMembers(@Param("unitId") Long unitId);

    /** 回收站分页：只查已软删（deleted=1）记录 */
    List<OrgMember> findRecycle(@Param("offset") long offset, @Param("pageSize") int pageSize);

    /** 回收站总数 */
    long countRecycle();

    /** 从回收站恢复（CAS：仅 deleted=1 可恢复）；返回影响行数 */
    int restoreById(@Param("id") Long id);

    /**
     * 学生当前在册的最高组织身份码（跨模块资格校验入口：评奖组织任职）。
     *
     * @param studentId 学生档案 ID
     * @return 最小身份码（1 负责人 ... 5 成员）；无在册任职返回 null
     */
    Integer findHighestRole(@Param("studentId") Long studentId);

}