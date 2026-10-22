package com.kk.stumanager.modules.dashboard.mapper;

import com.kk.stumanager.modules.dashboard.vo.DashboardChartItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 仪表盘统计数据访问层（第 44 课⑦）。
 *
 * 【为什么允许跨模块表】仪表盘是"只读聚合视图"：它把各模块的表当作数据源做 count，
 * 不承载任何业务规则（规则仍在各模块 Service）。写操作一律不在此处——
 * 教学上把它理解成"报表 SQL"，与"业务跨模块走 Service"的规矩不冲突。
 *
 * 【第 51 课】下线社团/学生会两项统计（首页改版为党团 + 师生四张数字卡）；
 * 新增党员/团员两项，口径与党团模块"身份推导"完全一致（见 XML 内注释），
 * 不在这里再实现一套身份判断——单一事实源仍在 PartyServiceImpl。
 *
 * 【统计口径】collegeId 有值 = 只统计该学院；null = 全校（admin）。
 * 空范围传 -1 而不是 null（空范围 ≠ 全范围，踩坑 #22）。
 */
@Mapper
public interface DashboardMapper {

    /** 在职教师数：持有 dean/secretary/counselor 任一角色、未删除未停用的去重用户 */
    long countTeachers(@Param("collegeId") Long collegeId);

    /** 在读学生数：stu_student 未删除且 status=0（在读） */
    long countStudents(@Param("collegeId") Long collegeId);

    /** 党员数：身份推导为预备党员/正式党员的党团档案数（口径见 XML） */
    long countPartyMembers(@Param("collegeId") Long collegeId);

    /** 在读学生按性别统计（0未知/1男/2女）。 */
    List<DashboardChartItemVO> countStudentsByGender(@Param("collegeId") Long collegeId);

    /** 按党支部统计党员数，党员身份口径与 countPartyMembers 完全一致。 */
    List<DashboardChartItemVO> countPartyMembersByBranch(@Param("collegeId") Long collegeId);

    /** 学生账号 → 学生档案 → 班级 → 学院；无档案/无班级/班级已删除返回 null */
    Long findCollegeIdByStudentUserId(@Param("userId") Long userId);

    /**
     * 待审批请假数（按角色口径）：
     * counselor=本班中"由辅导员级别负责"的单；college=本院中"由院长/学工书记级别负责"的单；
     * student=本人进行中；admin=全部进行中。
     *
     * 【第 57 课】层级可配 ⇒ "第几级归谁"由 leave_flow_level 决定，调用方按配置翻译成级别集合传入；
     * 空集合一律传 [-1]（空范围 ≠ 全范围，踩坑 #22）。
     */
    long countLeaveTodo(@Param("kind") String kind,
                        @Param("userId") Long userId,
                        @Param("collegeId") Long collegeId,
                        @Param("studentId") Long studentId,
                        @Param("counselorLevels") List<Integer> counselorLevels,
                        @Param("collegeLevels") List<Integer> collegeLevels);

    /**
     * 组织待办数（成立/解散申请 + 入社/任职申请，status=0）：
     * kind=college 限本院；admin 全校；其他返回 0（服务层短路，不打库）。
     */
    long countOrgTodo(@Param("kind") String kind, @Param("collegeId") Long collegeId);
}
