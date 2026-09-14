package com.kk.stumanager.modules.media.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaArticleCreate;
import com.kk.stumanager.modules.media.dto.MediaArticleQuery;
import com.kk.stumanager.modules.media.dto.MediaArticleUpdate;
import com.kk.stumanager.modules.media.dto.MediaPlatformCreate;
import com.kk.stumanager.modules.media.dto.MediaPlatformUpdate;
import com.kk.stumanager.modules.media.entity.MediaArticle;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import com.kk.stumanager.modules.media.mapper.MediaArticleMapper;
import com.kk.stumanager.modules.media.vo.MediaArticleVO;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 学院宣传统计服务测试（第 48 课重构版）。
 *
 * 覆盖：平台字典（唯一名/启停/引用保护删除）、作品（平台名快照/学院归属/跨院 404/
 * null 不修改与显式 0 清零）、统计（按平台与级别的院级范围口径）。
 */
@SpringBootTest
@Transactional
@DisplayName("媒体宣传统计服务测试")
class MediaServiceTest {

    @Autowired private MediaPlatformService platformService;
    @Autowired private MediaArticleService articleService;
    @Autowired private MediaArticleMapper articleMapper;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContext() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ==================== 脚手架 ====================

    private String unique() {
        return System.currentTimeMillis() + "-" + SEQ.incrementAndGet();
    }

    /** 建一个教师账号并绑角色/学院，返回用户 ID */
    private Long createTeacher(String roleCode, Long collegeId) {
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("mdt" + unique());
        reg.setPassword("123456");
        reg.setRealName("宣传测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(1);
        upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        Long roleId = sysRoleService.findAll().stream()
                .filter(r -> roleCode.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
        sysUserService.assignRoles(uid, List.of(roleId));
        return uid;
    }

    private Long loginAs(Long userId) {
        StpUtil.login(userId);
        return userId;
    }

    /** 新建一个启用平台（名称唯一），返回 ID */
    private Long newPlatform() {
        MediaPlatformCreate c = new MediaPlatformCreate();
        c.setName("测试平台" + unique());
        c.setSortOrder(9);
        return platformService.create(c);
    }

    private MediaArticleCreate articleDto(Long platformId, String title) {
        MediaArticleCreate d = new MediaArticleCreate();
        d.setPlatformId(platformId);
        d.setTitle(title);
        d.setLevel("校级");
        d.setPublishTime(LocalDate.now());
        d.setReadCount(100);
        d.setScore(new BigDecimal("3.50"));
        return d;
    }

    // ==================== 平台字典 ====================

    @Test
    @DisplayName("平台-唯一名/编辑改名/停用后不出现在下拉/无引用可删")
    void platformLifecycle() {
        loginAs(createTeacher("dean", 1L));
        Long id = newPlatform();
        String name = platformService.listEnabled().stream()
                .filter(p -> p.getId().equals(id)).findFirst().orElseThrow().getName();

        // 重名拒绝
        MediaPlatformCreate dup = new MediaPlatformCreate();
        dup.setName(name);
        assertThatThrownBy(() -> platformService.create(dup))
                .isInstanceOf(BusinessException.class).hasMessageContaining("已存在");

        // 改名成功（历史作品快照不受影响的验证在 articleSnapshot 用例）
        MediaPlatformUpdate upd = new MediaPlatformUpdate();
        upd.setName(name + "改名");
        upd.setSortOrder(9);
        upd.setStatus(1);
        platformService.update(id, upd);
        assertThat(platformService.listEnabled()).anyMatch(p -> p.getId().equals(id) && p.getName().endsWith("改名"));

        // 停用 → 下拉消失；删除（无作品引用）→ 软删
        upd.setStatus(0);
        platformService.update(id, upd);
        assertThat(platformService.listEnabled()).noneMatch(p -> p.getId().equals(id));
        platformService.delete(id);
        assertThat(platformService.listEnabled()).noneMatch(p -> p.getId().equals(id));
    }

    // ==================== 作品快照与范围 ====================

    @Test
    @DisplayName("作品-登记落平台名快照与登记人学院；平台改名历史行不变")
    void articleSnapshot() {
        Long deanId = createTeacher("dean", 1L);
        loginAs(deanId);
        Long pid = newPlatform();
        Long aid = articleService.create(articleDto(pid, "快照测试作品"));

        MediaArticle saved = articleMapper.findById(aid);
        String snapshot = saved.getPlatformName();
        assertThat(saved.getCollegeId()).isEqualTo(1L);   // 学院=登记人学院，前端没传
        assertThat(saved.getPlatformName()).isNotBlank();

        // 平台改名 → 历史作品快照保持登记当时的名字
        MediaPlatformUpdate pu = new MediaPlatformUpdate();
        pu.setName("改名后的平台" + unique());
        pu.setSortOrder(1);
        pu.setStatus(1);
        platformService.update(pid, pu);
        assertThat(articleMapper.findById(aid).getPlatformName()).isEqualTo(snapshot);
    }

    @Test
    @DisplayName("作品-停用平台不能登记(400)；不存在平台(404)")
    void articlePlatformGuards() {
        loginAs(createTeacher("secretary", 1L));
        Long pid = newPlatform();
        String pname = platformService.listEnabled().stream()
                .filter(p -> p.getId().equals(pid)).findFirst().orElseThrow().getName();
        MediaPlatformUpdate pu = new MediaPlatformUpdate();
        pu.setName(pname);
        pu.setSortOrder(0);
        pu.setStatus(0);
        // 用字典编辑接口把平台停用
        platformService.update(pid, pu);
        assertThatThrownBy(() -> articleService.create(articleDto(pid, "停用平台作品")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("停用");

        assertThatThrownBy(() -> articleService.create(articleDto(999999999L, "幽灵平台作品")))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("范围-院长A的作品院长B不可见(404)，admin 全量")
    void articleCollegeScope() {
        Long deanA = createTeacher("dean", 1L);
        loginAs(deanA);
        Long pid = newPlatform();
        Long aid = articleService.create(articleDto(pid, "院A宣传稿"));

        // 院长B（外国语学院）：分页查不到 + 详情/编辑/删除都按"不存在"处理（防探测 404）
        loginAs(createTeacher("dean", 2L));
        MediaArticleQuery qb = new MediaArticleQuery();
        qb.setKeyword("院A宣传稿");
        assertThat(articleService.page(qb).getTotal()).isZero();
        assertThatThrownBy(() -> articleService.detail(aid)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> articleService.delete(aid)).isInstanceOf(BusinessException.class);

        // admin：全量可见可删
        loginAs(sysUserService.findByUsername("admin").getId());
        MediaArticleQuery qadmin = new MediaArticleQuery();
        qadmin.setKeyword("院A宣传稿");
        PageResult<MediaArticleVO> page = articleService.page(qadmin);
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords().get(0).getCreatorName()).isEqualTo("宣传测试教师");
    }

    // ==================== 编辑语义与统计 ====================

    @Test
    @DisplayName("编辑-null 字段保持原值、显式 0 清零、换平台刷新快照")
    void articleUpdateSemantics() {
        loginAs(createTeacher("dean", 1L));
        Long pid1 = newPlatform();
        Long pid2 = newPlatform();
        Long aid = articleService.create(articleDto(pid1, "编辑语义作品"));

        MediaArticleUpdate half = new MediaArticleUpdate();
        half.setReadCount(0);            // 显式清零
        // 其余字段全部 null=不修改
        articleService.update(aid, half);
        MediaArticle after = articleMapper.findById(aid);
        assertThat(after.getReadCount()).isZero();
        assertThat(after.getScore()).isEqualByComparingTo(new BigDecimal("3.50"));  // 未动的保持
        assertThat(after.getLevel()).isEqualTo("校级");

        // 换平台：快照刷新为 pid2 的名称
        String p2name = platformService.listEnabled().stream()
                .filter(p -> p.getId().equals(pid2)).findFirst().orElseThrow().getName();
        MediaArticleUpdate swap = new MediaArticleUpdate();
        swap.setPlatformId(pid2);
        articleService.update(aid, swap);
        assertThat(articleMapper.findById(aid).getPlatformName()).isEqualTo(p2name);
    }

    @Test
    @DisplayName("统计-按平台/级别聚合数量与合计；院级范围生效")
    void articleStatistics() {
        Long deanA = createTeacher("dean", 1L);
        loginAs(deanA);
        Long pid = newPlatform();
        articleService.create(articleDto(pid, "统计稿一"));
        articleService.create(articleDto(pid, "统计稿二"));

        // 院B 登录：完全看不到院A 的量（新平台在院B 统计里 0 行）
        loginAs(createTeacher("dean", 2L));
        Map<String, Object> bStats = articleService.statistics();
        List<Map<String, Object>> bByPlatform = castList(bStats.get("byPlatform"));
        assertThat(bByPlatform).noneMatch(row -> String.valueOf(row.get("platformId")).equals(String.valueOf(pid)));

        // 院A 登录：该平台 2 篇、阅读合计 200
        loginAs(deanA);
        Map<String, Object> aStats = articleService.statistics();
        List<Map<String, Object>> byPlatform = castList(aStats.get("byPlatform"));
        Map<String, Object> row = byPlatform.stream()
                .filter(r -> String.valueOf(r.get("platformId")).equals(String.valueOf(pid)))
                .findFirst().orElseThrow();
        assertThat(((Number) row.get("articleCount")).longValue()).isEqualTo(2);
        assertThat(((Number) row.get("readTotal")).longValue()).isEqualTo(200L);
        List<Map<String, Object>> byLevel = castList(aStats.get("byLevel"));
        assertThat(byLevel).anyMatch(r -> "校级".equals(r.get("level")));
    }

    @Test
    @DisplayName("平台引用保护-有作品的平台不能删(400)，停用可以")
    void platformDeleteGuard() {
        loginAs(createTeacher("secretary", 1L));
        Long pid = newPlatform();
        articleService.create(articleDto(pid, "引用保护稿"));
        assertThatThrownBy(() -> platformService.delete(pid))
                .isInstanceOf(BusinessException.class).hasMessageContaining("停用");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> castList(Object value) {
        return (List<Map<String, Object>>) value;
    }
}
