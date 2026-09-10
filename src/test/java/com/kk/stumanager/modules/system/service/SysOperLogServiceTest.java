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
}
