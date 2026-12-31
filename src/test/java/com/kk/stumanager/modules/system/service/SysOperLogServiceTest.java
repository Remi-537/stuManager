package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysOperLogQuery;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import com.kk.stumanager.modules.system.mapper.SysOperLogMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 操作日志服务测试（日志是只读数据，测试查询 + 直接插一行再查）。
 */
@SpringBootTest
@Transactional
@DisplayName("操作日志服务测试")
class SysOperLogServiceTest {

    @Autowired
    private SysOperLogService sysOperLogService;   // 被测：查询服务
    @Autowired
    private SysOperLogMapper sysOperLogMapper;     // 辅助：直接造一行日志数据

    @Test
    @DisplayName("分页-能查到刚插入的日志")
    void page_shouldContainInsertedLog() {
        // Arrange：直接经 Mapper 插入一条日志（AOP 切面的写路径在这里绕开）
        SysOperLog logRow = new SysOperLog();
        logRow.setUserId(1L);
        logRow.setUsername("ut_tester");
        logRow.setModule("单元测试");
        logRow.setAction("插入日志");
        logRow.setIp("127.0.0.1");
        logRow.setResult(1);
        logRow.setCostTime(1L);
        logRow.setCreateTime(LocalDateTime.now());
        sysOperLogMapper.insert(logRow);

        // Act：用关键字分页查询
        SysOperLogQuery query = new SysOperLogQuery();
        query.setKeyword("单元测试");
        PageResult<SysOperLog> page = sysOperLogService.page(query);

        // Assert：能查到刚插入的那条（事务回滚后不污染库）
        assertThat(page.getTotal()).isGreaterThanOrEqualTo(1);
        assertThat(page.getRecords())
                .extracting(SysOperLog::getUsername)
                .contains("ut_tester");
    }

    @Test
    @DisplayName("分页-默认参数可用（不传页码不报错）")
    void page_shouldWorkWithDefaultParams() {
        PageResult<SysOperLog> page = sysOperLogService.page(new SysOperLogQuery());
        assertThat(page.getRecords()).isNotNull();   // 不报错即通过（默认 1/10 兜底）
    }

    @Test
    @DisplayName("登录热力图只统计可归属账号的登录记录")
    void statistics_shouldCountOnlyAttributableLoginEvents() {
        var before = sysOperLogService.statistics("7d", true, false);
        var operationsBefore = sysOperLogService.statistics("7d", false, true);
        String username = "审计统计测试账号";
        for (Long userId : new Long[] {1L, null}) {
            SysOperLog row = new SysOperLog();
            row.setUserId(userId);
            row.setUsername(username);
            row.setModule("认证");
            row.setAction("用户登录");
            row.setResult(0);
            row.setCostTime(15L);
            row.setCreateTime(LocalDateTime.now());
            sysOperLogMapper.insert(row);
        }

        SysOperLogQuery query = new SysOperLogQuery();
        query.setKeyword(username);
        query.setLoginOnly(true);
        query.setResult(0);
        assertThat(sysOperLogService.page(query).getTotal()).isEqualTo(1);

        var after = sysOperLogService.statistics("7d", true, false);
        assertThat(after.trend()).hasSize(7);
        long failuresBefore = before.heat().stream().mapToLong(cell -> cell.failed()).sum();
        long failuresAfter = after.heat().stream().mapToLong(cell -> cell.failed()).sum();
        assertThat(failuresAfter).isEqualTo(failuresBefore + 1);
        assertThat(sysOperLogService.statistics("24h", false, false).timeline())
                .anyMatch(entry -> entry.module().equals("认证") && entry.failed() >= 2);
        query.setLoginOnly(false);
        query.setOperationOnly(true);
        assertThat(sysOperLogService.page(query).getTotal()).isZero();
        assertThat(sysOperLogService.statistics("7d", false, true).trend()).isEqualTo(operationsBefore.trend());
    }
}
