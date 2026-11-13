package com.kk.stumanager.modules.party.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.party.dto.PartyApplyCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialAuditCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialUpdate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.vo.PartyDevelopDetailVO;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;
import com.kk.stumanager.modules.party.vo.PartyStepDictVO;

import java.util.List;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.entity.PartyDevMaterial;

/**
 * 党团业务接口（改造）。
 * 接口 = 能力契约：Controller 只认这里；Impl 负责兑现。
 *
 * 入党发展主线：递交申请（apply）→ 逐阶段传材料（material）→ 学生提交审核（submitStage）
 * → 教师逐条审材料（auditMaterial，打回联动回"进行中"）→ 书记推进（advance）→ 阶段5推完即毕业。
 */
public interface PartyService {

    /** 建档（profileType=1 学生档案同事务初始化阶段1流程行；=2 禁止），返回档案 ID */
    Long createProfile(PartyProfileCreate dto);

    /** 批量导入预检/提交共用：校验当前登录人具备建档角色（辅导员/书记/院长/admin）。 */
    void requireCreateRole();

    /** 批量导入预检：按人员类型校验写路径数据范围（学生按班级、教师按学院）。 */
    void assertCreateScope(int personType, Long classId, Long personUserId);

    /** 推进入党流程：必答材料全审过才放行，当前阶段 CAS 1→2 并开下一阶段行（阶段5完成即毕业，不再开行）；无请求体 */
    void advance(Long profileId);

    /** 提交阶段审核：当前阶段必答步骤各有 ≥1 张材料才放行，CAS 0→1（学生本人或教师代提交） */
    void submitStage(Long profileId);

    /** 档案分页（dean/书记本院 / 辅导员本班 / 学生本人；VO 带推导身份与材料进度） */
    PageResult<PartyProfileVO> profilePage(PartyProfileQuery query);

    /** 支部下拉选项（已存在的支部名称去重） */
    List<String> branchOptions();

    /** 发展步骤字典全量（stage+sort 升序） */
    List<PartyStepDictVO> stepList();

    /** 入党发展流程详情（院级范围闸：跨院/无权一律 404 防探测） */
    PartyDevelopDetailVO developDetail(Long profileId);

    /** 我的入党流程详情：无入党流程档案返回 null（前端据此显示"递交入党申请书"入口） */
    PartyDevelopDetailVO myDevelop();

    /** 递交入党申请书：建档+阶段1流程行+申请书材料三步一体，返回档案 ID */
    Long apply(PartyApplyCreate dto);

    /** 上传发展材料（白名单/查重/限9/阶段权限闸），返回材料 ID */
    Long addMaterial(PartyMaterialCreate dto);

    /** 编辑发展材料（换图自动重置待审；学生限当前阶段未过审材料） */
    void updateMaterial(Long id, PartyMaterialUpdate dto);

    /** 逻辑删除发展材料（学生限当前阶段未过审材料） */
    void deleteMaterial(Long id);

    /** 审核发展材料：打回必填意见；任一材料被打回 → 所属阶段 1→0 联动回"进行中" */
    void auditMaterial(Long id, PartyMaterialAuditCreate dto);

    /** 编辑档案（类型/支部/日期/备注；2 预备党员禁止；整改 17） */
    void updateProfile(Long id, PartyProfileCreate dto);

    /** 逻辑删除档案（整改 17） */
    void deleteProfile(Long id);

    /** 彻底删除档案（整改 17） */
    void deleteProfileHard(Long id);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的党团档案记录 */
    PageResult<PartyProfile> recyclePartyProfilePage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restorePartyProfile(Long id);


    /** 回收站分页（管理员）：查询已软删（deleted=1）的党团档案记录 */
    PageResult<PartyDevMaterial> recyclePartyDevMaterialPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restorePartyDevMaterial(Long id);

}
