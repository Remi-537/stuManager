package com.kk.stumanager.modules.org.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.org.dto.OrgApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgApplyReject;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberUpdate;
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.vo.MyOrgVO;
import com.kk.stumanager.modules.org.vo.OrgApplyVO;
import com.kk.stumanager.modules.org.vo.OrgMemberApplyVO;
import com.kk.stumanager.modules.org.vo.OrgMemberVO;
import com.kk.stumanager.modules.org.vo.OrgUnitTreeVO;
import com.kk.stumanager.modules.org.vo.OrgUnitVO;

import java.util.List;
import com.kk.stumanager.modules.org.entity.OrgUnit;
import com.kk.stumanager.modules.org.entity.OrgMember;

/**
 * 组织服务（社团 / 学生会及其部门 + 成员 + 成立/解散审批）。
 *
 * 权限模型：功能权限由 @SaCheckPermission 拦（接口能不能调），
 * 数据权限在 Service 判（这条数据能不能动）——两层防御缺一不可。
 * 正副职分界：正职(1)/团委副书记(3) 管组织与成员；正职(1)/副职(2)/团委副书记(3) 管活动与看名单。
 */
public interface OrgService {

    /** 组织树（除 admin 外只看本院） */
    List<OrgUnitTreeVO> unitTree();

    /** 组织详情 */
    OrgUnitVO unitDetail(Long id);

    /** 新建组织（仅院级管理者；负责人走申请审批流程） */
    Long createUnit(OrgUnitCreate dto);

    /** 编辑组织（正职/团委副书记/院级管理者，限本院/本组织） */
    void updateUnit(Long id, OrgUnitCreate dto);

    /** 删除组织（仅院级管理者；须无在册成员、无子组织） */
    void deleteUnit(Long id);

    /** 直接解散（仅院级管理者；成员全部置退出） */
    void dissolveUnit(Long id);

    /** 成员分页（院级限本院；正职/副职/团委副书记限本组织） */
    PageResult<OrgMemberVO> memberPage(Long unitId, OrgMemberQuery query);

    /** 添加成员（正职/团委副书记/院级管理者） */
    Long addMember(Long unitId, OrgMemberCreate dto);

    /** 编辑成员（改身份 / 置退出） */
    void updateMember(Long id, OrgMemberUpdate dto);

    /** 删除成员行 */
    void deleteMember(Long id);

    /** 我的组织（当前登录学生的在册身份） */
    List<MyOrgVO> myOrgs();

    /**
     * 当前登录学生是否是该组织的管理身份（正职/副职/团委副书记）。
     *
     * <p>跨模块能力（第 60 课）：活动模块要给 club_leader 开"办活动 + 生成签到码 + 确认发放 PU"的入口，
     * 但必须**限本组织**——发布人若不是该活动的 org_unit 负责人，越权一律按"活动不存在"处理（404 防探测）。
     * 判定口径与 OrgServiceImpl.managedUnitIdsByRoles 一致（含下属部门：学生会负责人管得到部门）；
     * 教师账号没有学生档案，恒返回 false，由其自身的角色权限兜底。
     *
     * @param unitId 组织 ID（可空 → false）
     * @return true = 当前登录学生可管理该组织
     */
    boolean isMyManagedUnit(Long unitId);

    /** 提交成立/解散申请 */
    Long submitApply(OrgApplyCreate dto);

    /** 我的申请记录 */
    PageResult<OrgApplyVO> myApplyPage(OrgApplyQuery query);

    /** 待我审批（院团委 secretary 限本院；admin 全量） */
    PageResult<OrgApplyVO> auditApplyPage(OrgApplyQuery query);

    /** 审批通过（成立→建组织+申请人入册；解散→组织解散+成员退出） */
    void approveApply(Long id);

    /** 审批驳回（意见必填） */
    void rejectApply(Long id, OrgApplyReject dto);

    /** 提交入社/任职申请（普通学生报名入组织可选部门；在册成员申请任职） */
    Long submitMemberApply(OrgMemberApplyCreate dto);

    /** 我的入社/任职申请 */
    PageResult<OrgMemberApplyVO> myMemberApplyPage(OrgMemberApplyQuery query);

    /** 待我审批（组织管理身份按所管组织；院级按本院；admin 全量） */
    PageResult<OrgMemberApplyVO> auditMemberApplyPage(OrgMemberApplyQuery query);

    /** 审批通过（入社→自动入册 rank=5；任职→改成员 rank + 补绑系统角色） */
    void approveMemberApply(Long id);

    /** 审批驳回（意见必填） */
    void rejectMemberApply(Long id, OrgApplyReject dto);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的社团与学生会记录 */
    PageResult<OrgUnit> recycleOrgUnitPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreOrgUnit(Long id);


    /** 回收站分页（管理员）：查询已软删（deleted=1）的社团与学生会记录 */
    PageResult<OrgMember> recycleOrgMemberPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreOrgMember(Long id);

    /**
     * 学生当前在册的最高组织身份码（跨模块资格校验入口：评奖组织任职）。
     *
     * @param studentId 学生档案 ID
     * @return 1 负责人 / 2 副职 / 3 团委副书记 / 4 干事 / 5 成员；无在册任职返回 null
     */
    Integer highestRole(Long studentId);

}
