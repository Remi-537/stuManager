package com.kk.stumanager.modules.apartment.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.annotation.ExcelProperty;
import com.kk.stumanager.modules.apartment.dto.ApartmentBedRow;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 导入模板与导出文件共享的列契约，不依赖数据库。 */
class ApartmentBedRowTest {
    @Test
    void hasExpectedColumnsAndCanRoundTrip() {
        List<String> headings = Arrays.stream(ApartmentBedRow.class.getDeclaredFields())
                .map(field -> field.getAnnotation(ExcelProperty.class))
                .sorted((left, right) -> Integer.compare(left.index(), right.index()))
                .map(column -> column.value()[0])
                .toList();
        assertThat(headings).containsExactly("学工号", "姓名", "预计入住日期(格式：2021-09-01)",
                "预计离宿时间(格式：2022-7-01)", "收费标准（元）", "住宿地址", "校区", "园区",
                "楼栋", "单元", "楼层", "套间", "房间", "床位");

        ApartmentBedRow row = new ApartmentBedRow();
        row.setStudentNo("SE2401");
        row.setBed("6号床");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EasyExcel.write(output, ApartmentBedRow.class).sheet().doWrite(List.of(row));
        List<ApartmentBedRow> imported = EasyExcel.read(new ByteArrayInputStream(output.toByteArray()))
                .head(ApartmentBedRow.class).sheet().doReadSync();
        assertThat(imported).singleElement().satisfies(item -> {
            assertThat(item.getStudentNo()).isEqualTo("SE2401");
            assertThat(item.getBed()).isEqualTo("6号床");
        });
    }
}
