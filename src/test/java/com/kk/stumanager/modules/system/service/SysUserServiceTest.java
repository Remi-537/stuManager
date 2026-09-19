package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.entity.SysUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 用户服务单元测试。
 *
 * 写法要点（学写测试从这里开始）：
 * - {@code @SpringBootTest}：拉起完整 Spring 容器（含数据库连接）——这叫"集成测试"；
 * - {@code @Transactional}：每个测试方法结束后【自动回滚】，写入的测试数据不污染库；
 * - 测试三段式 AAA：Arrange（准备数据）→ Act（执行）→ Assert（断言）。
 */
@SpringBootTest          // ① 启动整个 Spring 上下文，注入真实 Service + Mapper + 数据库
@Transactional          // ② 方法级事务：结束即回滚，测试数据不留痕
@DisplayName("用户服务测试")
class SysUserServiceTest {

    @Autowired
    private SysUserService sysUserService;   // 注入被测对象

    @Autowired
    private SysRoleService sysRoleService;   // 新增用户测试要绑定真实角色

    @Test
    @DisplayName("注册-应默认学生身份并加密密码")
    void register_shouldDefaultStudentAndEncodePassword() {
        // ===== Arrange：准备唯一用户名（时间戳防撞已存在账号）=====
        String username = "ut_reg_" + System.currentTimeMillis();
        SysUserRegister dto = new SysUserRegister();
        dto.setUsername(username);
        dto.setPassword("123456");

        // ===== Act：执行被测方法 =====
        Long id = sysUserService.register(dto);

        // ===== Assert：断言结果 =====
        assertThat(id).isNotNull();                          // 注册成功返回主键
        SysUser user = sysUserService.findByUsername(username);
        assertThat(user.getUserType()).isEqualTo(2);         // 自助注册默认学生身份
        assertThat(user.getPassword()).startsWith("$2a$");   // BCrypt 密文特征：$2a$ 开头
        assertThat(user.getPassword()).isNotEqualTo("123456"); // 绝不存明文
    }

    @Test
    @DisplayName("注册-重复账号应抛业务异常")
    void register_duplicateUsername_shouldThrow() {
        // Arrange：直接注册一个，再用同名注册一次
        String username = "ut_dup_" + System.currentTimeMillis();
        SysUserRegister dto = new SysUserRegister();
        dto.setUsername(username);
        dto.setPassword("123456");
        sysUserService.register(dto);

        // Act + Assert：assertThrows 断言"执行某操作必然抛某异常"
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysUserService.register(dto));
        assertThat(ex.getMessage()).contains("已存在");
    }

    @Test
    @DisplayName("登录-密码比对正确，错误密码抛 401")
    void login_shouldWorkWithRightPassword() {
        // Arrange：造一个用户
        String username = "ut_login_" + System.currentTimeMillis();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername(username);
        reg.setPassword("123456");
        sysUserService.register(reg);

        // 说明：login() 成功路径会调 StpUtil.login 写 Cookie，需要 Web 请求上下文；
        //       测试直连 Service 没有请求，因此成功路径改为直接验证"密文可逆比对"（登录的核心逻辑）
        SysUser user = sysUserService.findByUsername(username);
        boolean matched = new BCryptPasswordEncoder().matches("123456", user.getPassword());
        assertThat(matched).isTrue();   // BCrypt 校验通过 = 正确密码能登录

        // Act + Assert：错误密码 → 业务异常（该异常在 StpUtil.login 之前抛出，无需 Web 上下文）
        SysUserLogin bad = new SysUserLogin();
        bad.setUsername(username);
        bad.setPassword("wrong-password");
        assertThrows(BusinessException.class, () -> sysUserService.login(bad));
    }

    @Test
    @DisplayName("分页-默认只查未删除用户")
    void page_shouldExcludeDeletedByDefault() {
        // Arrange：注册一个新用户后软删
        String username = "ut_del_" + System.currentTimeMillis();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername(username);
        reg.setPassword("123456");
        Long id = sysUserService.register(reg);
        sysUserService.deleteSoft(id);   // 进回收站

        // Act：默认分页（deleted 未传）
        PageResult<SysUser> page = sysUserService.page(new SysUserQuery());

        // Assert：软删用户不在默认结果里
        List<String> usernames = page.getRecords().stream().map(SysUser::getUsername).toList();
        assertThat(usernames).doesNotContain(username);
    }

    @Test
    @DisplayName("软删-用户不可登录，硬删无需先软删")
    void deleteHard_shouldWorkWithoutSoftDeleteFirst() {
        // Arrange
        String username = "ut_hard_" + System.currentTimeMillis();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername(username);
        reg.setPassword("123456");
        Long id = sysUserService.register(reg);

        // Act + Assert：未软删直接硬删 → 允许（物理删除，无需先软删）
        sysUserService.deleteHard(id);
        assertThat(sysUserService.findByUsername(username)).isNull();

        // 软删场景：登录查询不到（findByUsername 排除已删）
        String username2 = "ut_soft_" + System.currentTimeMillis();
        SysUserRegister reg2 = new SysUserRegister();
        reg2.setUsername(username2);
        reg2.setPassword("123456");
        Long id2 = sysUserService.register(reg2);
        sysUserService.deleteSoft(id2);
        assertThat(sysUserService.findByUsername(username2)).isNull();

        // 软删后也可硬删成功
        sysUserService.deleteHard(id2);
    }

    @Test
    @DisplayName("编辑-只覆盖提交字段")
    void update_shouldOnlyApplySubmittedFields() {
        // Arrange
        String username = "ut_upd_" + System.currentTimeMillis();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername(username);
        reg.setPassword("123456");
        reg.setRealName("原名");
        Long id = sysUserService.register(reg);

        // Act：只改姓名和电话
        SysUserUpdate dto = new SysUserUpdate();
        dto.setRealName("新名");
        dto.setPhone("13800000000");
        sysUserService.update(id, dto);

        // Assert：姓名电话已改；身份/状态保持原值（未提交字段不被覆盖）
        SysUser user = sysUserService.findById(id);
        assertThat(user.getRealName()).isEqualTo("新名");
        assertThat(user.getPhone()).isEqualTo("13800000000");
        assertThat(user.getUserType()).isEqualTo(2);
        assertThat(user.getStatus()).isZero();
    }

    @Test
    @DisplayName("编辑-个人照片地址应写入数据库")
    void update_shouldPersistAvatarUrl() {
        String username = "ut_avatar_" + System.currentTimeMillis();
        SysUserRegister register = new SysUserRegister();
        register.setUsername(username);
        register.setPassword("123456");
        Long id = sysUserService.register(register);

        SysUserUpdate update = new SysUserUpdate();
        update.setAvatarUrl("/api-dev/file/view/2026/09/avatar.jpg");
        sysUserService.update(id, update);

        assertThat(sysUserService.findById(id).getAvatarUrl())
                .isEqualTo("/api-dev/file/view/2026/09/avatar.jpg");
    }

    @Test
    @DisplayName("编辑-教师扩展档案字段应写入数据库")
    void update_shouldPersistTeacherProfile() {
        String username = "ut_teacher_profile_" + System.currentTimeMillis();
        SysUserRegister register = new SysUserRegister();
        register.setUsername(username);
        register.setPassword("123456");
        Long id = sysUserService.register(register);

        SysUserUpdate update = new SysUserUpdate();
        update.setGender(1);
        update.setBirthDate(LocalDate.of(1985, 6, 15));
        update.setDepartment("软件工程系");
        update.setJobTitle("副教授");
        update.setHireDate(LocalDate.of(2012, 9, 1));
        update.setEducation("博士研究生");
        update.setOfficeLocation("信息楼 302");
        sysUserService.update(id, update);

        SysUser result = sysUserService.findById(id);
        assertThat(result.getGender()).isEqualTo(1);
        assertThat(result.getBirthDate()).isEqualTo(LocalDate.of(1985, 6, 15));
        assertThat(result.getDepartment()).isEqualTo("软件工程系");
        assertThat(result.getJobTitle()).isEqualTo("副教授");
        assertThat(result.getEducation()).isEqualTo("博士研究生");
        assertThat(result.getOfficeLocation()).isEqualTo("信息楼 302");
    }

    @Test
    @DisplayName("新增-管理员建号可指定身份/学院/初始角色，密码加密")
    void create_shouldSetTypeCollegeAndRoles() {
        // Arrange：找一个真实角色（辅导员）用于初始绑定
        Long counselorRoleId = sysRoleService.findAll().stream()
                .filter(r -> "counselor".equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();

        String username = "ut_create_" + System.currentTimeMillis();
        SysUserCreate dto = new SysUserCreate();
        dto.setUsername(username);
        dto.setPassword("123456");
        dto.setRealName("新增教师");
        dto.setUserType(1);
        dto.setUserNo("T" + System.currentTimeMillis());
        dto.setCollegeId(1L);
        dto.setRoleIds(List.of(counselorRoleId));

        // Act
        Long id = sysUserService.create(dto);

        // Assert：身份/学院/密码/角色全部落到位
        assertThat(id).isNotNull();
        SysUser user = sysUserService.findById(id);
        assertThat(user.getUserType()).isEqualTo(1);              // 管理员建号默认教师（此处显式传 1）
        assertThat(user.getCollegeId()).isEqualTo(1L);            // 教师数据范围依赖学院
        assertThat(user.getStatus()).isZero();
        assertThat(user.getPassword()).startsWith("$2a$");        // BCrypt 密文
        assertThat(user.getPassword()).isNotEqualTo("123456");
        assertThat(sysUserService.findRoleCodes(id)).contains("counselor");
    }

    @Test
    @DisplayName("新增-可选字段传空串不会撞唯一键（空串归一为 null）")
    void create_shouldTreatBlankOptionalFieldsAsNull() {
        // 背景（第 34 课 E2E 挖出的真 bug）：前端"不填工号"传的是空串而不是 null，
        // 而 user_no 上有唯一键 uk_user_no —— 第一条空串能插进去，第二条就撞唯一键，
        // 表现为「新增用户」点一下弹 500 系统异常。
        SysUserCreate a = new SysUserCreate();
        a.setUsername("ut_blank_a_" + System.currentTimeMillis());
        a.setPassword("123456");
        a.setRealName("空工号A");
        a.setUserNo("");
        a.setPhone("");
        a.setEmail("");

        SysUserCreate b = new SysUserCreate();
        b.setUsername("ut_blank_b_" + System.currentTimeMillis());
        b.setPassword("123456");
        b.setRealName("空工号B");
        b.setUserNo("");
        b.setPhone("");
        b.setEmail("");

        Long idA = sysUserService.create(a);
        Long idB = sysUserService.create(b);   // 修复前：这一行抛唯一键异常 → 500

        // 断言：空串落库为 null（而不是 ''），两个用户都建成功
        assertThat(sysUserService.findById(idA).getUserNo()).isNull();
        assertThat(sysUserService.findById(idB).getUserNo()).isNull();
        assertThat(sysUserService.findById(idA).getPhone()).isNull();
    }

    @Test
    @DisplayName("新增-重复账号应抛业务异常")
    void create_duplicateUsername_shouldThrow() {
        String username = "ut_create_dup_" + System.currentTimeMillis();
        SysUserCreate dto = new SysUserCreate();
        dto.setUsername(username);
        dto.setPassword("123456");
        sysUserService.create(dto);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysUserService.create(dto));
        assertThat(ex.getMessage()).contains("已存在");
    }
}
