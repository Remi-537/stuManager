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
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.dto.EduMajorQuery;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.vo.EduMajorVO;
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
 * 专业服务测试（手写 SQL + 逻辑外键校验 + 引用保护链）。
 *
 * 专业与学院同为单表样板，多出来的考点正是本类重点：
 * ① 逻辑外键的应用层校验：数据库没建物理外键，collegeId 的有效性靠 Service 校验——
 *    学院不存在、学院已软删都不是有效归属，一律 400；
 * ② VO 联表：分页/详情 LEFT JOIN 带出 collegeName（实体装不下别的表的字段，出参放宽到 VO）；
 * ③ 跨院联动（评审修复）：专业换学院时，其下班级的 college_id 必须同步，
 *    否则班级"所属学院"与专业"所属学院"失配；
 * ④ 引用保护链（专业→班级）：专业下有未删班级时软删/彻底删都拒绝 400；
 *    保护链只统计未删除的班级——班级先软删，专业即可删；
 * ⑤ 软删口径：update/delete 都先用 findByIdAny 判"不存在或已软删 → 404"，
 *    彻底删除是物理 DELETE，之后 findByIdAny 也查不到。
 *
 * 关于"谁能建/改"：专业的角色闸在 Controller 层的 @SaCheckPermission("system:major:*")，
 * 本测试直接调 Service（绕过 Web 注解），验证的是 Service 内的数据规则闸——
 * 与 EduClassServiceTest 同口径；登录态照项目样板统一初始化。
 */
@SpringBootTest
@Transactional
@DisplayName("专业服务测试")
class EduMajorServiceTest {

    @Autowired private EduMajorService eduMajorService;
    @Autowired private EduMajorMapper eduMajorMapper;     // 直查 findByIdAny：断言 deleted 标记/物理删除
    @Autowired private EduCollegeService eduCollegeService;   // 跨模块只走 Service 接口：建/删学院
    @Autowired private EduClassService eduClassService;       // 建班级触发引用保护、断言跨院联动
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

    private int seq() {
        return SEQ.incrementAndGet();
    }

    /** 专业入参快捷构造（sort/status 留空 → 验证 Service 的默认 0 兜底） */
    private EduMajorCreate majorDto(String code, String name, Long collegeId) {
        EduMajorCreate d = new EduMajorCreate();
        d.setMajorCode(code);
        d.setMajorName(name);
        d.setCollegeId(collegeId);
        return d;
    }

    /** 建一个全新学院，返回其 ID（联动/软删用例的干净归属） */
    private Long createCollege() {
        EduCollegeCreate c = new EduCollegeCreate();
        c.setCollegeCode("UTC" + System.currentTimeMillis() + seq());
        c.setCollegeName("测试学院" + seq());
        return eduCollegeService.create(c);
    }

    /** 在指定学院+专业下建一个班级（引用保护链用例的前置；编码唯一防撞） */
    private Long createClassUnder(Long collegeId, Long majorId) {
        EduClassCreate c = new EduClassCreate();
        c.setClassCode("UTK" + System.currentTimeMillis() + seq());
        c.setClassName("引用保护测试班级");
        c.setGrade("2025");
        c.setCollegeId(collegeId);
        c.setMajorId(majorId);
        return eduClassService.create(c);
    }

    // ===== 一、新增（查重 + 逻辑外键 + 默认值） =====

    @Test
    @DisplayName("新增-成功：主键回填、sort/status 默认 0、详情 JOIN 带出学院名")
    void create_shouldPersistWithDefaultsAndJoinedCollegeName() {
        String code = "UTM" + System.currentTimeMillis() + seq();
        Long id = eduMajorService.create(majorDto(code, "测试专业", 1L));

        EduMajorVO vo = eduMajorService.findById(id);
        assertThat(vo.getMajorCode()).isEqualTo(code);
        assertThat(vo.getCollegeId()).isEqualTo(1L);
        assertThat(vo.getCollegeName()).isEqualTo("计算机学院");   // LEFT JOIN 带出
        assertThat(vo.getSort()).isZero();
        assertThat(vo.getStatus()).isZero();
        assertThat(vo.getCreateTime()).isNotNull();                // 创建时间由后端生成
    }

    @Test
    @DisplayName("新增-编码重复 400：撞种子码 SE 与同码二次插入都被拦")
    void create_duplicateCode_shouldThrow400() {
        // 撞种子编码（lesson10 种子里 SE=软件工程）
        assertBiz(() -> eduMajorService.create(majorDto("SE", "冒名专业", 1L)),
                ErrorCode.BAD_REQUEST);

        // 同一新码插两次：第二次被 findByCode 查重拦截（查重含软删行，防同码混淆）
        String code = "UTM" + System.currentTimeMillis() + seq();
        eduMajorService.create(majorDto(code, "测试专业", 1L));
        assertBiz(() -> eduMajorService.create(majorDto(code, "测试专业二号", 1L)),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("新增-学院不存在 400（逻辑外键的应用层校验）")
    void create_collegeMissing_shouldThrow400() {
        assertBiz(() -> eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                        "幽灵专业", 999999L)),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("新增-学院已软删 400（软删学院不是有效归属）")
    void create_collegeSoftDeleted_shouldThrow400() {
        Long collegeId = createCollege();
        eduCollegeService.delete(collegeId);   // 新学院下无专业 → 软删成功

        // 校验用的 findById 只查未删除：软删学院查不到 → 拒绝挂靠
        assertBiz(() -> eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                        "挂软删学院专业", collegeId)),
                ErrorCode.BAD_REQUEST);
    }

    // ===== 二、详情（404 兜底 + 软删语义） =====

    @Test
    @DisplayName("详情-不存在 404；软删后 404 但 findByIdAny 仍见 deleted=1")
    void findById_missingOrSoftDeleted_shouldThrow404() {
        assertBiz(() -> eduMajorService.findById(999999L), ErrorCode.NOT_FOUND);

        Long id = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "软删专业", 1L));
        eduMajorService.delete(id);   // 无班级 → 软删成功
        assertBiz(() -> eduMajorService.findById(id), ErrorCode.NOT_FOUND);
        assertThat(eduMajorMapper.findByIdAny(id).getDeleted()).isEqualTo(1);   // 数据还在库里
    }

    // ===== 三、编辑（引用键不可变 + 跨院联动） =====

    @Test
    @DisplayName("编辑-改名/改学院生效、编码不可改、null 字段保持原值")
    void update_shouldChangeFieldsButNotCode() {
        String code = "UTM" + System.currentTimeMillis() + seq();
        Long collegeId = createCollege();
        Long id = eduMajorService.create(majorDto(code, "原 name专业", collegeId));

        // 全字段覆盖：编码试图改成 HACK——引用键契约，动态 UPDATE 根本不含 major_code
        EduMajorCreate upd = majorDto("HACK", "改名专业", 1L);
        upd.setSort(8);
        upd.setStatus(1);
        eduMajorService.update(id, upd);
        EduMajorVO after = eduMajorService.findById(id);
        assertThat(after.getMajorCode()).isEqualTo(code);   // 编码不可变
        assertThat(after.getMajorName()).isEqualTo("改名专业");
        assertThat(after.getCollegeId()).isEqualTo(1L);     // 归属学院可调整
        assertThat(after.getCollegeName()).isEqualTo("计算机学院");
        assertThat(after.getSort()).isEqualTo(8);
        assertThat(after.getStatus()).isEqualTo(1);

        // 只传必填：sort/status 为 null 被 <set> 跳过，保持原值不清零
        eduMajorService.update(id, majorDto(code, "再改名专业", 1L));
        EduMajorVO after2 = eduMajorService.findById(id);
        assertThat(after2.getMajorName()).isEqualTo("再改名专业");
        assertThat(after2.getSort()).isEqualTo(8);
        assertThat(after2.getStatus()).isEqualTo(1);
    }

    @Test
    @DisplayName("编辑-不存在或已软删都 404（findByIdAny + deleted 标记双判）")
    void update_missingOrSoftDeleted_shouldThrow404() {
        assertBiz(() -> eduMajorService.update(999999L,
                        majorDto("UTM" + System.currentTimeMillis() + seq(), "幽灵专业", 1L)),
                ErrorCode.NOT_FOUND);

        // update 与 create 不同：用 findByIdAny 再判 deleted——已软删的行"看得见但不许改"
        Long id = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "短命专业", 1L));
        eduMajorService.delete(id);
        assertBiz(() -> eduMajorService.update(id, majorDto("UTM" + System.currentTimeMillis() + seq(),
                        "改软删专业", 1L)),
                ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("编辑-目标学院不存在 400（调整院系同样过逻辑外键校验）")
    void update_collegeMissing_shouldThrow400() {
        Long id = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "待调院专业", 1L));
        assertBiz(() -> eduMajorService.update(id, majorDto("UTM" + System.currentTimeMillis() + seq(),
                        "待调院专业", 999999L)),
                ErrorCode.BAD_REQUEST);
        // 校验失败发生在 UPDATE 之前：归属未被改动
        assertThat(eduMajorService.findById(id).getCollegeId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("编辑-跨院移动：其下班级的 college_id 联动同步（评审修复，防院别失配）")
    void update_moveAcrossColleges_shouldSyncClassCollege() {
        // 建全新链路：学院X → 专业 → 班级（班级创建自带"专业必须属于学院"一致性校验）
        Long collegeX = createCollege();
        Long majorId = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "联动专业", collegeX));
        Long classId = createClassUnder(collegeX, majorId);
        assertThat(eduClassService.findById(classId).getCollegeId()).isEqualTo(collegeX);

        // 专业移到种子外国语学院(2)：班级 college_id 必须跟着走
        eduMajorService.update(majorId, majorDto("UTM" + System.currentTimeMillis() + seq(),
                "联动专业", 2L));
        assertThat(eduMajorService.findById(majorId).getCollegeId()).isEqualTo(2L);
        assertThat(eduClassService.findById(classId).getCollegeId()).isEqualTo(2L);
    }

    // ===== 四、删除（引用保护链 + 软删/彻底删） =====

    @Test
    @DisplayName("删除-引用保护：专业下有未删班级 400（软删与彻底删同一道闸）")
    void delete_withClasses_shouldThrow400() {
        // 种子专业 1（软件工程 SE）下有班级 SE2401 等 → 拒绝
        assertBiz(() -> eduMajorService.delete(1L), ErrorCode.BAD_REQUEST);

        // 自建链路同样拦截：学院 → 专业 → 班级，软删/彻底删都 400
        Long collegeId = createCollege();
        Long majorId = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "有班级专业", collegeId));
        createClassUnder(collegeId, majorId);
        assertBiz(() -> eduMajorService.delete(majorId), ErrorCode.BAD_REQUEST);
        assertBiz(() -> eduMajorService.deleteHard(majorId), ErrorCode.BAD_REQUEST);
        // 数据未被动过：专业仍是未删除状态
        assertThat(eduMajorMapper.findByIdAny(majorId).getDeleted()).isZero();
    }

    @Test
    @DisplayName("删除-保护链只统计未删班级：班级先软删后专业可删")
    void delete_afterClassesSoftDeleted_shouldSucceed() {
        Long collegeId = createCollege();
        Long majorId = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "先删班级专业", collegeId));
        Long classId = createClassUnder(collegeId, majorId);

        eduClassService.delete(classId);    // 班级下无学生 → 软删成功
        eduMajorService.delete(majorId);    // 保护链查不到"未删班级" → 放行

        assertThat(eduMajorMapper.findByIdAny(majorId).getDeleted()).isEqualTo(1);
    }

    @Test
    @DisplayName("删除-软删成功 deleted=1；重复软删 404 而不是静默成功")
    void delete_twice_shouldThrow404() {
        Long id = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "重复删专业", 1L));
        eduMajorService.delete(id);
        // delete 先判 findByIdAny + deleted 标记：已软删 → 404
        assertBiz(() -> eduMajorService.delete(id), ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("彻底删除-不存在 404；物理删除后 findByIdAny 也查不到")
    void deleteHard_shouldPhysicallyRemove() {
        assertBiz(() -> eduMajorService.deleteHard(999999L), ErrorCode.NOT_FOUND);

        // deleteHard 只判"行存在"：无需先软删即可直接彻底删除（以代码为准）
        Long id = eduMajorService.create(majorDto("UTM" + System.currentTimeMillis() + seq(),
                "彻底删专业", 1L));
        eduMajorService.deleteHard(id);
        assertThat(eduMajorMapper.findByIdAny(id)).isNull();   // 物理 DELETE，不可恢复
    }

    // ===== 五、分页（过滤 + 兜底 + 上限 + 软删不可见） =====

    @Test
    @DisplayName("分页-collegeId 过滤、keyword 模糊、参数兜底与上限、软删不可见")
    void page_filterDefaultsCapAndSoftDeleteInvisible() {
        // collegeId 过滤：学院 1 的种子专业（SE/CS）至少 2 个，且全部带学院名
        EduMajorQuery q1 = new EduMajorQuery();
        q1.setCollegeId(1L);
        PageResult<EduMajorVO> p1 = eduMajorService.page(q1);
        assertThat(p1.getTotal()).isGreaterThanOrEqualTo(2);
        assertThat(p1.getRecords()).allMatch(vo -> vo.getCollegeId().equals(1L));
        assertThat(p1.getRecords()).allMatch(vo -> vo.getCollegeName() != null);

        // 兜底：空参数 → 第 1 页、每页 10 条；上限：pageSize=500 收敛到 100
        PageResult<EduMajorVO> p2 = eduMajorService.page(new EduMajorQuery());
        assertThat(p2.getRecords()).hasSizeLessThanOrEqualTo(10);
        EduMajorQuery big = new EduMajorQuery();
        big.setPageSize(500);
        assertThat(eduMajorService.page(big).getRecords()).hasSizeLessThanOrEqualTo(100);

        // keyword 唯一命中自己；软删后 Service 恒覆盖 deleted=0 → 传 deleted=1 也查不到
        String code = "UTM" + System.currentTimeMillis() + seq();
        Long id = eduMajorService.create(majorDto(code, "关键字专业", 1L));
        EduMajorQuery kw = new EduMajorQuery();
        kw.setKeyword(code);
        assertThat(eduMajorService.page(kw).getTotal()).isEqualTo(1);

        eduMajorService.delete(id);
        EduMajorQuery hacked = new EduMajorQuery();
        hacked.setKeyword(code);
        hacked.setDeleted(1);
        assertThat(eduMajorService.page(hacked).getTotal()).isZero();
    }
}
