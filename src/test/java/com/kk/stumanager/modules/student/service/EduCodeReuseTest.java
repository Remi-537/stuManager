package com.kk.stumanager.modules.student.service;

import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduClassImport;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.dto.OrgImportClassRow;
import com.kk.stumanager.modules.student.dto.OrgImportCollegeRow;
import com.kk.stumanager.modules.student.dto.OrgImportMajorRow;
import com.kk.stumanager.modules.student.dto.OrgImportMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 学院、专业、班级编码复用的真实 MySQL 回归，包含重复删建、导入和并发快照。 */
@SpringBootTest
class EduCodeReuseTest {
    @Autowired private EduCollegeService colleges;
    @Autowired private EduMajorService majors;
    @Autowired private EduClassService classes;
    @Autowired private OrgImportService organizations;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;

    enum Kind {
        COLLEGE("edu_college", "college_code"),
        MAJOR("edu_major", "major_code"),
        CLASS("edu_class", "class_code");

        final String table;
        final String codeColumn;

        Kind(String table, String codeColumn) {
            this.table = table;
            this.codeColumn = codeColumn;
        }
    }

    private String code() {
        return "R61" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private Long create(Kind kind, String code, String name) {
        return switch (kind) {
            case COLLEGE -> {
                EduCollegeCreate dto = new EduCollegeCreate();
                dto.setCollegeCode(code);
                dto.setCollegeName(name);
                yield colleges.create(dto);
            }
            case MAJOR -> {
                EduMajorCreate dto = new EduMajorCreate();
                dto.setMajorCode(code);
                dto.setMajorName(name);
                dto.setCollegeId(1L);
                yield majors.create(dto);
            }
            case CLASS -> {
                EduClassCreate dto = new EduClassCreate();
                dto.setClassCode(code);
                dto.setClassName(name);
                dto.setCollegeId(1L);
                dto.setMajorId(1L);
                dto.setGrade("2026");
                yield classes.create(dto);
            }
        };
    }

    private void delete(Kind kind, Long id) {
        switch (kind) {
            case COLLEGE -> colleges.delete(id);
            case MAJOR -> majors.delete(id);
            case CLASS -> classes.delete(id);
        }
    }

    private void restore(Kind kind, Long id) {
        switch (kind) {
            case COLLEGE -> colleges.restoreEduCollege(id);
            case MAJOR -> majors.restoreEduMajor(id);
            case CLASS -> classes.restoreEduClass(id);
        }
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    @Transactional
    @DisplayName("重复删建允许多条历史；恢复冲突定位到新记录，删除占用者后可恢复")
    void repeatedReuseAndRestore(Kind kind) {
        String code = code();
        Long first = create(kind, code, "历史一号");
        delete(kind, first);
        Long second = create(kind, code, "历史二号");
        delete(kind, second);
        Long current = create(kind, code, "当前记录");

        BusinessException duplicate = assertThrows(BusinessException.class,
                () -> create(kind, code, "重复记录"));
        assertThat(duplicate.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        assertThat(duplicate.getMessage()).contains(code, "当前记录", "id=" + current);
        BusinessException conflict = assertThrows(BusinessException.class, () -> restore(kind, first));
        assertThat(conflict.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        assertThat(conflict.getMessage()).contains("当前记录", "id=" + current, "恢复");
        assertThat(count(kind, code, 0)).isEqualTo(1);
        assertThat(count(kind, code, 1)).isEqualTo(2);

        delete(kind, current);
        // 恢复只改 deleted，不得重置停用状态等原有字段。
        jdbc.update("UPDATE " + kind.table + " SET status=1 WHERE id=?", first);
        restore(kind, first);
        assertThat(jdbc.queryForObject("SELECT status FROM " + kind.table + " WHERE id=?",
                Integer.class, first)).isEqualTo(1);
        assertThat(count(kind, code, 0)).isEqualTo(1);
        assertThat(count(kind, code, 1)).isEqualTo(2);
    }

    private int count(Kind kind, String code, int deleted) {
        // 表名/列名只能来自固定枚举；业务值始终绑定参数。
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + kind.table + " WHERE "
                + kind.codeColumn + "=? AND deleted=?", Integer.class, code, deleted);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    @Transactional
    @DisplayName("大小写等价与数据库一致，停用记录仍占码")
    void databaseCollationAndDisabledRecord(Kind kind) {
        String code = code().toUpperCase(Locale.ROOT);
        Long id = create(kind, code, "停用但未删除");
        jdbc.update("UPDATE " + kind.table + " SET status=1 WHERE id=?", id);
        BusinessException duplicate = assertThrows(BusinessException.class,
                () -> create(kind, code.toLowerCase(Locale.ROOT), "大小写重复"));
        assertThat(duplicate.getMessage()).contains("停用但未删除", "id=" + id);
        delete(kind, id);
        assertThat(create(kind, code.toLowerCase(Locale.ROOT), "软删后可复用")).isNotEqualTo(id);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    @DisplayName("并发同码写入只有一条成功，旧快照下仍能定位唯一键冲突者")
    void concurrentCreateWithOldSnapshot(Kind kind) throws Exception {
        String code = code();
        CountDownLatch ready = new CountDownLatch(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var requests = List.of("并发甲", "并发乙").stream().map(name -> executor.submit(() -> {
                try {
                    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                        // 在两个事务内先建立可重复读快照，再放行；两方都会通过活跃编码预检。
                        assertThat(count(kind, code, 0)).isZero();
                        ready.countDown();
                        try {
                            if (!ready.await(20, TimeUnit.SECONDS)) throw new AssertionError("并发请求未就绪");
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new AssertionError(e);
                        }
                        create(kind, code, name);
                    });
                    return "200";
                } catch (BusinessException e) {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(e.getMessage()).contains(code, "并发", "id=");
                    return "400:" + e.getMessage();
                }
            })).toList();
            String a = requests.get(0).get(30, TimeUnit.SECONDS);
            String b = requests.get(1).get(30, TimeUnit.SECONDS);
            assertThat(List.of(a, b)).filteredOn(value -> value.equals("200")).hasSize(1);
            assertThat(List.of(a, b)).filteredOn(value -> value.startsWith("400:")).hasSize(1);
            assertThat(count(kind, code, 0)).isEqualTo(1);        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
            jdbc.update("DELETE FROM " + kind.table + " WHERE " + kind.codeColumn + "=?", code);
        }
    }

    @Test
    @Transactional
    @DisplayName("同码父级有历史行时，导入校验与正式导入只解析当前学院/专业，班级编码可复用")
    void importResolvesCurrentParentsAndReusesClassCode() {
        String collegeCode = code();
        Long oldCollege = create(Kind.COLLEGE, collegeCode, "历史学院");
        delete(Kind.COLLEGE, oldCollege);
        Long collegeId = create(Kind.COLLEGE, collegeCode, "当前学院");
        String majorCode = code();
        EduMajorCreate major = new EduMajorCreate();
        major.setCollegeId(collegeId);
        major.setMajorCode(majorCode);
        major.setMajorName("历史专业");
        Long oldMajor = majors.create(major);
        majors.delete(oldMajor);
        major.setMajorName("当前专业");
        Long majorId = majors.create(major);
        String classCode = code();
        Long oldClass = create(Kind.CLASS, classCode, "历史班级");
        classes.delete(oldClass);

        byte[] excel = excel(classCode, collegeCode, majorCode);
        assertThat(classes.checkImport(new ByteArrayInputStream(excel)).getSuccess()).isEqualTo(1);
        var imported = classes.importExcel(new ByteArrayInputStream(excel));
        assertThat(imported.getErrors()).isEmpty();
        assertThat(imported.getSuccess()).isEqualTo(1);
        Long activeClassId = jdbc.queryForObject("SELECT id FROM edu_class WHERE class_code=? AND deleted=0",
                Long.class, classCode);
        assertThat(classes.findById(activeClassId).getCollegeId()).isEqualTo(collegeId);
        assertThat(classes.findById(activeClassId).getMajorId()).isEqualTo(majorId);
        assertThat(activeClassId).isNotEqualTo(oldClass);
    }

    @Test
    @Transactional
    @DisplayName("组织导入可复用回收站编码，未删除记录忽略大小写占用编码")
    void organizationImportReusesDeletedCodes() {
        String collegeCode = code();
        String majorCode = code();
        String classCode = code();
        delete(Kind.COLLEGE, create(Kind.COLLEGE, collegeCode, "历史学院"));
        delete(Kind.MAJOR, create(Kind.MAJOR, majorCode, "历史专业"));
        delete(Kind.CLASS, create(Kind.CLASS, classCode, "历史班级"));

        byte[] workbook = organizationWorkbook(collegeCode, majorCode, classCode);
        var preview = organizations.preview(new ByteArrayInputStream(workbook), OrgImportMode.CREATE_ONLY);
        assertThat(preview.getIssues()).isEmpty();
        assertThat(preview.isCanCommit()).isTrue();

        var result = organizations.commit(new ByteArrayInputStream(workbook), OrgImportMode.CREATE_ONLY);
        assertThat(result.isCommitted()).isTrue();
        assertThat(result.getCollegeCreated()).isEqualTo(1);
        assertThat(result.getMajorCreated()).isEqualTo(1);
        assertThat(result.getClassCreated()).isEqualTo(1);

        byte[] lowercaseWorkbook = organizationWorkbook(
                collegeCode.toLowerCase(Locale.ROOT),
                majorCode.toLowerCase(Locale.ROOT),
                classCode.toLowerCase(Locale.ROOT));
        var duplicate = organizations.preview(new ByteArrayInputStream(lowercaseWorkbook), OrgImportMode.UPSERT);
        assertThat(duplicate.isCanCommit()).isTrue();
        var skipped = organizations.commit(
                new ByteArrayInputStream(lowercaseWorkbook), OrgImportMode.SKIP_EXISTING);
        assertThat(skipped.isCommitted()).isTrue();
        assertThat(skipped.getSkipped()).isEqualTo(3);
    }

    private byte[] organizationWorkbook(String collegeCode, String majorCode, String classCode) {
        OrgImportCollegeRow college = new OrgImportCollegeRow();
        college.setCollegeCode(collegeCode);
        college.setCollegeName("当前学院");
        OrgImportMajorRow major = new OrgImportMajorRow();
        major.setMajorCode(majorCode);
        major.setMajorName("当前专业");
        major.setCollegeCode(collegeCode);
        OrgImportClassRow clazz = new OrgImportClassRow();
        clazz.setClassCode(classCode);
        clazz.setClassName("当前班级");
        clazz.setGrade("2026");
        clazz.setCollegeCode(collegeCode);
        clazz.setMajorCode(majorCode);

        var output = new ByteArrayOutputStream();
        try (var writer = EasyExcel.write(output).build()) {
            writer.write(List.of(college), EasyExcel.writerSheet(0, "学院").head(OrgImportCollegeRow.class).build());
            writer.write(List.of(major), EasyExcel.writerSheet(1, "专业").head(OrgImportMajorRow.class).build());
            writer.write(List.of(clazz), EasyExcel.writerSheet(2, "班级").head(OrgImportClassRow.class).build());
        }
        return output.toByteArray();
    }

    private byte[] excel(String classCode, String collegeCode, String majorCode) {
        EduClassImport row = new EduClassImport();
        row.setClassCode(classCode);
        row.setClassName("当前导入班级");
        row.setGrade("2026");
        row.setCollegeCode(collegeCode);
        row.setMajorCode(majorCode);
        var output = new ByteArrayOutputStream();
        EasyExcel.write(output, EduClassImport.class).sheet("班级导入").doWrite(List.of(row));
        return output.toByteArray();
    }
}
