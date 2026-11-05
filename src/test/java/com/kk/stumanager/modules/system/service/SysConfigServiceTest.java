package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysConfigCreate;
import com.kk.stumanager.modules.system.dto.SysConfigQuery;
import com.kk.stumanager.modules.system.entity.SysConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 系统参数服务测试。
 */
@SpringBootTest
@Transactional
@DisplayName("系统参数服务测试")
class SysConfigServiceTest {

    @Autowired
    private SysConfigService sysConfigService;

    @Test
    @DisplayName("按键读取-系统名称")
    void findByKey_shouldReturnSystemName() {
        SysConfig config = sysConfigService.findByKey("system.name");
        assertThat(config).isNotNull();
        assertThat(config.getConfigValue()).isEqualTo("学工管理系统");   // 种子数据
    }

    @Test
    @DisplayName("分页-包含两条基础种子参数（范围断言，边界场景 #24：不断言总数）")
    void page_shouldContainSeededConfigs() {
        PageResult<SysConfig> page = sysConfigService.page(new SysConfigQuery());
        // 库里可能陆续新增参数（如 leave.maxDays），所以断言"包含"而不是"恰好两条"
        assertThat(page.getTotal()).isGreaterThanOrEqualTo(2);
        assertThat(page.getRecords()).extracting(SysConfig::getConfigKey)
                .contains("system.name", "system.pageSize");
    }

    @Test
    @DisplayName("新增-键查重")
    void create_shouldRejectDuplicateKey() {
        // Arrange
        String key = "ut.cfg." + System.currentTimeMillis();
        SysConfigCreate dto = new SysConfigCreate();
        dto.setConfigKey(key);
        dto.setConfigValue("v1");

        // Act：首次成功
        Long id = sysConfigService.create(dto);
        assertThat(id).isNotNull();

        // Assert：同键再来 → 拒绝
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysConfigService.create(dto));
        assertThat(ex.getMessage()).contains("参数键已存在");
    }

    @Test
    @DisplayName("编辑-值可改、键不可改")
    void update_shouldChangeValueButNotKey() {
        // Arrange：建参数
        String key = "ut.cfg2." + System.currentTimeMillis();
        SysConfigCreate dto = new SysConfigCreate();
        dto.setConfigKey(key);
        dto.setConfigValue("v1");
        Long id = sysConfigService.create(dto);

        // Act：改值
        SysConfigCreate upd = new SysConfigCreate();
        upd.setConfigValue("v2");
        sysConfigService.update(id, upd);

        // Assert：值变了；键不变（引用键契约）
        SysConfig config = sysConfigService.findById(id);
        assertThat(config.getConfigValue()).isEqualTo("v2");
        assertThat(config.getConfigKey()).isEqualTo(key);
    }

    @Test
    @DisplayName("删除-不存在 ID 抛 404")
    void delete_shouldThrow404ForMissing() {
        assertThrows(BusinessException.class, () -> sysConfigService.delete(999999L));
    }
}
