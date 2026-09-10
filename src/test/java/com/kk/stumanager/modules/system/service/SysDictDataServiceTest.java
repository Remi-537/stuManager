package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysDictDataCreate;
import com.kk.stumanager.modules.system.dto.SysDictDataQuery;
import com.kk.stumanager.modules.system.entity.SysDictData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 字典数据服务测试。
 */
@SpringBootTest
@Transactional
@DisplayName("字典数据服务测试")
class SysDictDataServiceTest {

    @Autowired
    private SysDictDataService sysDictDataService;

    @Test
    @DisplayName("分页-性别字典三条")
    void page_shouldReturnThreeForGender() {
        SysDictDataQuery query = new SysDictDataQuery();
        query.setDictCode("gender");
        PageResult<SysDictData> page = sysDictDataService.page(query);
        // 第 31 课修正后与 stu_student.gender 口径一致：未知 / 男 / 女
        assertThat(page.getTotal()).isEqualTo(3);
        assertThat(page.getRecords()).extracting(SysDictData::getDictLabel)
                .contains("未知", "男", "女");
    }

    @Test
    @DisplayName("新增-同编码下值唯一")
    void create_shouldRejectDuplicateValue() {
        // Arrange：给 gender 增加"保密"=9（0/1/2 已被 未知/男/女 占用）
        SysDictDataCreate dto = new SysDictDataCreate();
        dto.setDictCode("gender");
        dto.setDictLabel("保密");
        dto.setDictValue("9");
        Long id = sysDictDataService.create(dto);
        assertThat(id).isNotNull();

        // Act + Assert：重复值 0（"未知"的值）→ 拒绝
        SysDictDataCreate dup = new SysDictDataCreate();
        dup.setDictCode("gender");
        dup.setDictLabel("未知二号");
        dup.setDictValue("0");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysDictDataService.create(dup));
        assertThat(ex.getMessage()).contains("已存在字典值");
    }

    @Test
    @DisplayName("编辑-label 可改、value 不可改")
    void update_shouldKeepValueUnchanged() {
        // Arrange：新增一条
        SysDictDataCreate dto = new SysDictDataCreate();
        dto.setDictCode("gender");
        dto.setDictLabel("保密");
        dto.setDictValue("9");
        Long id = sysDictDataService.create(dto);

        // Act：只改 label
        SysDictDataCreate upd = new SysDictDataCreate();
        upd.setDictLabel("保密(改)");
        sysDictDataService.update(id, upd);

        // Assert：label 变了；dictValue/dictCode 保持原值（业务引用键契约）
        SysDictData data = sysDictDataService.findById(id);
        assertThat(data.getDictLabel()).isEqualTo("保密(改)");
        assertThat(data.getDictValue()).isEqualTo("9");
        assertThat(data.getDictCode()).isEqualTo("gender");
    }

    @Test
    @DisplayName("下拉-按 sort 升序返回启用项")
    void findByDictCode_shouldReturnSortedEnabledItems() {
        List<SysDictData> list = sysDictDataService.findByDictCode("gender");
        assertThat(list).hasSize(3);
        // sort 1/2/3 → 未知(0) / 男(1) / 女(2)，与 stu_student.gender 编码一一对应
        assertThat(list.get(0).getDictLabel()).isEqualTo("未知");
        assertThat(list.get(0).getDictValue()).isEqualTo("0");
        assertThat(list.get(1).getDictLabel()).isEqualTo("男");
        assertThat(list.get(1).getDictValue()).isEqualTo("1");
        assertThat(list.get(2).getDictLabel()).isEqualTo("女");
        assertThat(list.get(2).getDictValue()).isEqualTo("2");
    }
}
