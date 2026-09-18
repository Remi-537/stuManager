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
 */
@Mapper
public interface DashboardMapper {

    /** 在职教师数：持有 dean/secretary/counselor 任一角色、未删除未停用的去重用户 */
    long countTeachers();

    /** 在读学生数：stu_student 未删除且 status=0（在读） */
    long countStudents();

    /** 党员数：身份推导为预备党员/正式党员的党团档案数（口径见 XML） */
    long countPartyMembers();

    /** 团员数：profile_type=3 且未删除的党团档案数 */
    long countLeagueMembers();

    /** 在读学生按性别统计（0未知/1男/2女）。 */
    List<DashboardChartItemVO> countStudentsByGender();

    /** 按党支部统计党员数，党员身份口径与 countPartyMembers 完全一致。 */
    List<DashboardChartItemVO> countPartyMembersByBranch();

    /**
     * 待审批请假数（按角色口径）：
     * counselor=本班待辅导员批(status=1)；college=本院待书记批(status=2)；student=本人进行中；admin=全部待批。
     */
    long countLeaveTodo(@Param("kind") String kind,
                        @Param("userId") Long userId,
                        @Param("collegeId") Long collegeId,
                        @Param("studentId") Long studentId);

    /**
     * 组织待办数（成立/解散申请 + 入社/任职申请，status=0）：
     * kind=college 限本院；admin 全校；其他返回 0（服务层短路，不打库）。
     */
    long countOrgTodo(@Param("kind") String kind, @Param("collegeId") Long collegeId);
}
