package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysDictTypeCreate;
import com.kk.stumanager.modules.system.dto.SysDictTypeQuery;
import com.kk.stumanager.modules.system.entity.SysDictType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 字典类型服务测试。
 */
@SpringBootTest
@Transactional
@DisplayName("字典类型服务测试")
class SysDictTypeServiceTest {

    @Autowired
    private SysDictTypeService sysDictTypeService;

    @Test
    @DisplayName("分页-包含基础种子类型（范围断言，踩坑 #24：不断言总数）")
    void page_shouldReturnThreeSeededTypes() {
        PageResult<SysDictType> page = sysDictTypeService.page(new SysDictTypeQuery());
        // 字典类型会随业务模块增加（如资助的 fund_type/difficulty_level），断言"包含"而非"恰好 N 个"
        assertThat(page.getTotal()).isGreaterThanOrEqualTo(3);
        assertThat(page.getRecords()).extracting(SysDictType::getDictCode)
                .contains("gender", "user_status", "leave_type");
    }

    @Test
    @DisplayName("新增-编码查重")
    void create_shouldRejectDuplicateCode() {
        // Arrange：唯一编码
        String code = "ut_type_" + System.currentTimeMillis();
        SysDictTypeCreate dto = new SysDictTypeCreate();
        dto.setDictCode(code);
        dto.setDictName("测试类型");

        // Act：首次新增成功
        Long id = sysDictTypeService.create(dto);
        assertThat(id).isNotNull();

        // Assert：同编码再来一次 → 业务异常
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysDictTypeService.create(dto));
        assertThat(ex.getMessage()).contains("类型编码已存在");
    }

    @Test
    @DisplayName("删除-有数据的类型禁止删除")
    void delete_shouldRefuseWhenDataExists() {
        // Arrange：gender 类型下有"未知/男/女"三条数据（第 31 课口径）→ 查它的 id
        PageResult<SysDictType> page = sysDictTypeService.page(new SysDictTypeQuery());
        Long genderId = page.getRecords().stream()
                .filter(t -> "gender".equals(t.getDictCode()))
                .findFirst().orElseThrow().getId();

        // Act + Assert：有数据 → 拒绝
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysDictTypeService.delete(genderId));
        assertThat(ex.getMessage()).contains("禁止删除");
    }

    @Test
    @DisplayName("编辑与删除-空类型可删")
    void updateAndDelete_shouldWorkForEmptyType() {
        // Arrange：建一个空类型
        String code = "ut_empty_" + System.currentTimeMillis();
        SysDictTypeCreate dto = new SysDictTypeCreate();
        dto.setDictCode(code);
        dto.setDictName("空类型");
        Long id = sysDictTypeService.create(dto);

        // Act：改名 + 删除
        SysDictTypeCreate upd = new SysDictTypeCreate();
        upd.setDictCode(code);
        upd.setDictName("空类型改");
        sysDictTypeService.update(id, upd);
        assertThat(sysDictTypeService.findById(id).getDictName()).isEqualTo("空类型改");
        sysDictTypeService.delete(id);

        // Assert：删除后再查 404
        assertThrows(BusinessException.class, () -> sysDictTypeService.findById(id));
    }
}
