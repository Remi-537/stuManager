package com.kk.stumanager.modules.student.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduCollegeQuery;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 学院服务测试（手写 SQL 单表样板 + 引用保护链）。
 *
 * 覆盖学院模块的四个核心契约：
 * ① 编码查重：仅未删除记录占码，软删后可同码重建，历史引用保留原 ID；
 * ② 编辑契约：collegeCode 是业务引用键，动态 UPDATE 根本不含这一列；
 *    null 字段被 XML &lt;set&gt; 跳过，保持数据库原值（不传排序 ≠ 清零排序）；
 * ③ 引用保护链（学院→专业）：学院下有未删专业时软删/彻底删都拒绝 400，防孤儿数据；
 *    保护链只统计未删除的专业——专业先软删，学院即可删；
 * ④ 软删语义：delete 只是 deleted=1，findById 立刻 404，findByIdAny 仍可见；
 *    彻底删除是物理 DELETE，之后 findByIdAny 也查不到。
 *
 * 关于"谁能建/改"：学院的角色闸在 Controller 层的 @SaCheckPermission("system:college:*")，
 * 本测试直接调 Service（绕过 Web 注解），验证的是 Service 内的数据规则闸——
 * 与 EduClassServiceTest 同口径；登录态照项目样板统一初始化。
 */
@SpringBootTest
@Transactional
@DisplayName("学院服务测试")
class EduCollegeServiceTest {

    @Autowired private EduCollegeService eduCollegeService;
    @Autowired private EduCollegeMapper eduCollegeMapper;   // 直查 findByIdAny：断言 deleted 标记/物理删除
    @Autowired private EduMajorService eduMajorService;     // 跨模块只走 Service 接口：建专业触发引用保护
    @Autowired private SysUserService sysUserService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock 手动初始化上下文（样板来自 PartyServiceTest）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    /** 最小可用的响应 mock（Cookie 写入等操作全部空实现，够 Sa-Token 内部调用即可） */
    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ===== 工具方法 =====

    /** 断言业务异常且错误码相符（只断言 ErrorCode，不断言中文文案——文案易变，样板来自 OrgUnitServiceTest） */
    private void assertBiz(Executable action, ErrorCode code) {
        BusinessException ex = assertThrows(BusinessException.class, action);
        assertThat(ex.getErrorCode()).isEqualTo(code);
    }

    /** 唯一编码：时间戳 + 自增序列，保证同一轮测试内互不撞码（列宽 20，长度安全） */
    private String uniqueCode() {
        return "UTC" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    /** 学院入参快捷构造（sort/status 留空 → 验证 Service 的默认 0 兜底） */
    private EduCollegeCreate collegeDto(String code, String name) {
        EduCollegeCreate d = new EduCollegeCreate();
        d.setCollegeCode(code);
        d.setCollegeName(name);
        return d;
    }

    /** 在指定学院下建一个专业（引用保护链用例的前置） */
    private Long createMajorUnder(Long collegeId) {
        EduMajorCreate mc = new EduMajorCreate();
        mc.setMajorCode("UTM" + System.currentTimeMillis() + SEQ.incrementAndGet());
        mc.setMajorName("引用保护测试专业");
        mc.setCollegeId(collegeId);
        return eduMajorService.create(mc);
    }

    // ===== 一、新增（查重 + 默认值） =====

    @Test
    @DisplayName("新增-成功：主键回填、sort/status 默认 0、创建时间后端生成")
    void create_shouldPersistWithDefaults() {
        String code = uniqueCode();
        Long id = eduCollegeService.create(collegeDto(code, "测试学院"));

        // 查回验证：useGeneratedKeys 回填的主键可查到，可选字段走了默认值兜底
        EduCollege saved = eduCollegeService.findById(id);
        assertThat(saved.getCollegeCode()).isEqualTo(code);
        assertThat(saved.getCollegeName()).isEqualTo("测试学院");
        assertThat(saved.getSort()).isZero();
        assertThat(saved.getStatus()).isZero();
        assertThat(saved.getDeleted()).isZero();
        assertThat(saved.getCreateTime()).isNotNull();   // 创建时间由后端生成，不信任前端
    }

    @Test
    @DisplayName("新增-编码重复 400：撞种子码 CS 与同码二次插入都被拦")
    void create_duplicateCode_shouldThrow400() {
        // 撞种子编码（lesson9 种子里 CS=计算机学院）
        assertBiz(() -> eduCollegeService.create(collegeDto("CS", "冒名学院")),
                ErrorCode.BAD_REQUEST);

        // 同一新码插两次：第二次被活跃编码查重拦截
        String code = uniqueCode();
        eduCollegeService.create(collegeDto(code, "测试学院"));
        assertBiz(() -> eduCollegeService.create(collegeDto(code, "测试学院二号")),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("新增-软删后可复用编码，旧记录仍在回收站")
    void create_afterSoftDelete_sameCodeCanBeReused() {
        String code = uniqueCode();
        Long id = eduCollegeService.create(collegeDto(code, "短命学院"));
        eduCollegeService.delete(id);   // 无专业 → 软删成功

        Long replacementId = eduCollegeService.create(collegeDto(code, "原码重建学院"));
        assertThat(replacementId).isNotEqualTo(id);
        assertThat(eduCollegeMapper.findByIdAny(id).getDeleted()).isEqualTo(1);
        assertThat(eduCollegeMapper.findActiveByCode(code).getId()).isEqualTo(replacementId);
    }

    // ===== 二、详情（404 兜底 + 软删语义） =====

    @Test
    @DisplayName("详情-不存在 404；软删后 404 但 findByIdAny 仍见 deleted=1")
    void findById_missingOrSoftDeleted_shouldThrow404() {
        // 不存在的 ID → 404（不让上层去猜 null 的含义）
        assertBiz(() -> eduCollegeService.findById(999999L), ErrorCode.NOT_FOUND);

        // 软删后：findById（只查未删）404，但数据还在库里——软删是可恢复的逻辑删除
        Long id = eduCollegeService.create(collegeDto(uniqueCode(), "软删学院"));
        eduCollegeService.delete(id);
        assertBiz(() -> eduCollegeService.findById(id), ErrorCode.NOT_FOUND);
        assertThat(eduCollegeMapper.findByIdAny(id).getDeleted()).isEqualTo(1);
    }

    // ===== 三、编辑（引用键不可变 + 动态 UPDATE） =====

    @Test
    @DisplayName("编辑-名称/排序/状态生效、编码不可改、null 字段保持原值")
    void update_shouldChangeFieldsButNotCode() {
        String code = uniqueCode();
        Long id = eduCollegeService.create(collegeDto(code, "原名学院"));

        // 全字段覆盖：编码试图改成 HACK——引用键契约，不生效
        EduCollegeCreate upd = collegeDto("HACK", "改名学院");
        upd.setSort(9);
        upd.setStatus(1);
        eduCollegeService.update(id, upd);
        EduCollege after = eduCollegeService.findById(id);
        assertThat(after.getCollegeCode()).isEqualTo(code);   // 编码不可变
        assertThat(after.getCollegeName()).isEqualTo("改名学院");
        assertThat(after.getSort()).isEqualTo(9);
        assertThat(after.getStatus()).isEqualTo(1);

        // 只传名称：sort/status 为 null 被动态 UPDATE 的 <set> 跳过，保持原值不清零
        EduCollegeCreate onlyName = collegeDto(code, "再改名学院");
        eduCollegeService.update(id, onlyName);
        EduCollege after2 = eduCollegeService.findById(id);
        assertThat(after2.getCollegeName()).isEqualTo("再改名学院");
        assertThat(after2.getSort()).isEqualTo(9);
        assertThat(after2.getStatus()).isEqualTo(1);
    }

    @Test
    @DisplayName("编辑-不存在 404（findById 兜底）")
    void update_missing_shouldThrow404() {
        assertBiz(() -> eduCollegeService.update(999999L, collegeDto(uniqueCode(), "幽灵学院")),
                ErrorCode.NOT_FOUND);
    }

    // ===== 四、删除（引用保护链 + 软删/彻底删） =====

    @Test
    @DisplayName("删除-引用保护：学院下有未删专业 400（软删与彻底删同一道闸）")
    void delete_withMajors_shouldThrow400() {
        // 种子学院 1（计算机学院）下有未删专业 SE/CS → 拒绝
        assertBiz(() -> eduCollegeService.delete(1L), ErrorCode.BAD_REQUEST);

        // 自建链路同样拦截：建学院 → 挂专业 → 软删/彻底删都 400
        Long collegeId = eduCollegeService.create(collegeDto(uniqueCode(), "有专业学院"));
        createMajorUnder(collegeId);
        assertBiz(() -> eduCollegeService.delete(collegeId), ErrorCode.BAD_REQUEST);
        assertBiz(() -> eduCollegeService.deleteHard(collegeId), ErrorCode.BAD_REQUEST);
        // 数据未被动过：学院仍是未删除状态
        assertThat(eduCollegeMapper.findByIdAny(collegeId).getDeleted()).isZero();
    }

    @Test
    @DisplayName("删除-保护链只统计未删专业：专业先软删后学院可删")
    void delete_afterMajorsSoftDeleted_shouldSucceed() {
        Long collegeId = eduCollegeService.create(collegeDto(uniqueCode(), "先删专业学院"));
        Long majorId = createMajorUnder(collegeId);

        eduMajorService.delete(majorId);      // 专业下无班级 → 软删成功
        eduCollegeService.delete(collegeId);  // 保护链查不到"未删专业" → 放行

        assertThat(eduCollegeMapper.findByIdAny(collegeId).getDeleted()).isEqualTo(1);
    }

    @Test
    @DisplayName("删除-软删成功 deleted=1；重复软删 404 而不是静默成功")
    void delete_twice_shouldThrow404() {
        Long id = eduCollegeService.create(collegeDto(uniqueCode(), "重复删学院"));
        eduCollegeService.delete(id);
        // delete 先走 findById（只查未删）：已软删的行查不到 → 404
        assertBiz(() -> eduCollegeService.delete(id), ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("彻底删除-不存在 404；物理删除后 findByIdAny 也查不到")
    void deleteHard_shouldPhysicallyRemove() {
        assertBiz(() -> eduCollegeService.deleteHard(999999L), ErrorCode.NOT_FOUND);

        // deleteHard 用 findByIdAny 校验：无需先软删即可直接彻底删除（以代码为准）
        Long id = eduCollegeService.create(collegeDto(uniqueCode(), "彻底删学院"));
        eduCollegeService.deleteHard(id);
        assertThat(eduCollegeMapper.findByIdAny(id)).isNull();   // 物理 DELETE，不可恢复
    }

    // ===== 五、分页（兜底 + 上限 + keyword + 软删不可见） =====

    @Test
    @DisplayName("分页-参数兜底 1/10、上限 100、keyword 模糊命中、软删不可见")
    void page_defaultsCapKeywordAndSoftDeleteInvisible() {
        // 兜底：空参数 → 第 1 页、每页 10 条；种子里至少 3 个学院
        PageResult<EduCollege> p1 = eduCollegeService.page(new EduCollegeQuery());
        assertThat(p1.getTotal()).isGreaterThanOrEqualTo(3);
        assertThat(p1.getRecords()).hasSizeLessThanOrEqualTo(10);

        // 上限：pageSize=500 被收敛到 100（架构文档 9.2 整改 #15，防一次拉全表）
        EduCollegeQuery big = new EduCollegeQuery();
        big.setPageSize(500);
        assertThat(eduCollegeService.page(big).getRecords()).hasSizeLessThanOrEqualTo(100);

        // keyword 模糊匹配编码/名称：唯一编码只命中自己
        String code = uniqueCode();
        Long id = eduCollegeService.create(collegeDto(code, "关键字学院"));
        EduCollegeQuery kw = new EduCollegeQuery();
        kw.setKeyword(code);
        PageResult<EduCollege> p3 = eduCollegeService.page(kw);
        assertThat(p3.getTotal()).isEqualTo(1);
        assertThat(p3.getRecords().get(0).getId()).isEqualTo(id);

        // 软删不可见：Service 恒把 deleted 覆盖为 0——即使调用方恶意传 deleted=1 也查不到回收站
        eduCollegeService.delete(id);
        EduCollegeQuery hacked = new EduCollegeQuery();
        hacked.setKeyword(code);
        hacked.setDeleted(1);
        assertThat(eduCollegeService.page(hacked).getTotal()).isZero();
    }
}
