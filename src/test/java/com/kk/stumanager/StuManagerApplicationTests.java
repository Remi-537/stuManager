package com.kk.stumanager;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional  // 测试后自动回滚
@DisplayName("用户服务集成测试")
class StuManagerApplicationTests {    @Autowired
    private SysUserService sysUserService;


    @Test
    @DisplayName("测试 Spring 上下文加载")
    void contextLoads() {
        assertThat(sysUserService).isNotNull();
    }

    @Test
    @DisplayName("分页查询用户 - 应返回用户列表")
    void getAllUserTest() {
        // 执行（findAll 已移除，改为分页查询）
        SysUserQuery query = new SysUserQuery();
        PageResult<SysUser> page = sysUserService.page(query);

        // 验证
        assertNotNull(page.getRecords(), "返回结果不应为 null");
        page.getRecords().forEach(user -> {
            assertNotNull(user.getId(), "用户 ID 不应为 null");
            assertNotNull(user.getUsername(), "用户名不应为 null");
        });
    }
}