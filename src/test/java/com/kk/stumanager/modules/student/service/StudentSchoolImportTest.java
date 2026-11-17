package com.kk.stumanager.modules.student.service;

import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.modules.student.controller.StuStudentController;
import com.kk.stumanager.modules.student.dto.*;
import com.kk.stumanager.modules.student.entity.*;
import com.kk.stumanager.modules.student.mapper.*;
import com.kk.stumanager.modules.student.service.impl.StuStudentImportListener;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StudentSchoolImportTest {
    private static final List<String> HEADERS = List.of("学号ID", "学号", "姓名", "性别", "学院名称", "专业名称", "班级名称",
            "学历层次", "考生号", "年级", "学制", "民族", "政治面貌", "出生日期", "入学日期", "生源地", "证件类型", "证件号码",
            "籍贯", "手机号码", "邮政编码", "家庭地址", "家庭电话", "入学总分", "考生类别", "考生来源", "考试类型", "毕业中学");
    private final StuStudentService students = mock(StuStudentService.class);
    private final SysUserService users = mock(SysUserService.class);
    private final EduClassMapper classes = mock(EduClassMapper.class);
    private final EduCollegeMapper colleges = mock(EduCollegeMapper.class);
    private final EduMajorMapper majors = mock(EduMajorMapper.class);

    StudentSchoolImportTest() {
        EduCollege college = new EduCollege(); college.setId(1L); college.setCollegeName("信息学院");
        EduMajor major = new EduMajor(); major.setId(2L); major.setCollegeId(1L); major.setMajorName("软件工程");
        EduClass clazz = new EduClass(); clazz.setId(3L); clazz.setClassName("2026级软件工程1班");
        clazz.setCollegeId(1L); clazz.setMajorId(2L); clazz.setGrade("2026");
        when(colleges.findAllActive()).thenReturn(List.of(college));
        when(majors.findAllActive()).thenReturn(List.of(major));
        when(classes.findAllActive()).thenReturn(List.of(clazz));
        InitialCredentialVO credential = new InitialCredentialVO(); credential.setInitialPassword("test-only");
        when(students.createWithCredential(any())).thenReturn(credential);
    }

    private StuStudentImportTemplate sample() {
        StuStudentImportTemplate row = new StuStudentImportTemplate();
        row.setSchoolStudentId("00001234567890123456"); row.setStudentNo("0020260001"); row.setName("测试学生");
        row.setGender("女"); row.setCollegeName("信息学院"); row.setMajorName("软件工程"); row.setClassName("2026级软件工程1班");
        row.setEducationLevel("本科"); row.setCandidateNo("002626000000000001"); row.setEnrollYear("2026"); row.setStudyLength("4");
        row.setNationality("汉族"); row.setPoliticalStatus("共青团员"); row.setBirthDate("2008-06-15"); row.setEnrollmentDate("2026-09-01");
        row.setSourceProvince("江苏省南京市"); row.setIdType("居民身份证"); row.setIdNumber("320102200806150019");
        row.setNativePlace("江苏南京"); row.setPhone1("13800000000"); row.setPostalCode("021000");
        row.setFamilyAddress("家庭详细地址"); row.setHomePhone("025-12345678"); row.setTotalScore("505.50");
        row.setCandidateCategory("普通高中应届毕业生"); row.setCandidateSource("普通高中"); row.setExamType("普通高考"); row.setHighSchool("测试中学");
        return row;
    }

    private byte[] excel(StuStudentImportTemplate sample) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out, StuStudentImportTemplate.class).sheet("学生导入").doWrite(List.of(sample));
        return out.toByteArray();
    }

    private StuStudentImportResult read(byte[] bytes, boolean dryRun) {
        StuStudentImportListener listener = new StuStudentImportListener(students, users, classes, colleges, majors, dryRun);
        EasyExcel.read(new ByteArrayInputStream(bytes), StuStudentImport.class, listener).sheet().headRowNumber(1).doRead();
        return listener.getResult();
    }

    private StuStudentCreate captured() {
        ArgumentCaptor<StuStudentCreate> dto = ArgumentCaptor.forClass(StuStudentCreate.class);
        verify(students).createWithCredential(dto.capture()); return dto.getValue();
    }

    @Test
    void all28SchoolHeadersRoundTripWithoutLosingIdsOrNewFields() throws Exception {
        byte[] bytes = excel(sample());
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Row head = workbook.getSheetAt(0).getRow(0);
            assertThat(head.getLastCellNum()).isEqualTo((short)28);
            for (int i = 0; i < HEADERS.size(); i++) assertThat(head.getCell(i).getStringCellValue()).isEqualTo(HEADERS.get(i));
            assertThat(workbook.getSheetAt(0).getRow(1).getCell(0).getCellType()).isEqualTo(CellType.STRING);
        }
        assertThat(read(bytes, false).getSuccess()).isEqualTo(1);
        StuStudentCreate dto = captured();
        assertThat(dto.getSchoolStudentId()).isEqualTo("00001234567890123456");
        assertThat(dto.getStudentNo()).isEqualTo("0020260001");
        assertThat(dto.getName()).isEqualTo("测试学生"); assertThat(dto.getGender()).isEqualTo(2);
        assertThat(dto.getClassId()).isEqualTo(3L); assertThat(dto.getEducationLevel()).isEqualTo("本科");
        assertThat(dto.getCandidateNo()).isEqualTo("002626000000000001"); assertThat(dto.getEnrollYear()).isEqualTo("2026");
        assertThat(dto.getStudyLength()).isEqualTo("4"); assertThat(dto.getNationality()).isEqualTo("汉族");
        assertThat(dto.getPoliticalStatus()).isEqualTo("共青团员"); assertThat(dto.getBirthDate()).isEqualTo(LocalDate.of(2008,6,15));
        assertThat(dto.getEnrollmentDate()).isEqualTo(LocalDate.of(2026,9,1)); assertThat(dto.getSourceProvince()).isEqualTo("江苏省南京市");
        assertThat(dto.getIdType()).isEqualTo("居民身份证"); assertThat(dto.getIdCard()).isEqualTo("320102200806150019");
        assertThat(dto.getNativePlace()).isEqualTo("江苏南京"); assertThat(dto.getPhone()).isEqualTo("13800000000");
        assertThat(dto.getPostalCode()).isEqualTo("021000"); assertThat(dto.getContactAddress()).isEqualTo("家庭详细地址");
        assertThat(dto.getHomePhone()).isEqualTo("025-12345678"); assertThat(dto.getTotalScore()).isEqualByComparingTo(new BigDecimal("505.50"));
        assertThat(dto.getCandidateCategory()).isEqualTo("普通高中应届毕业生"); assertThat(dto.getCandidateSource()).isEqualTo("普通高中");
        assertThat(dto.getExamType()).isEqualTo("普通高考"); assertThat(dto.getHighSchool()).isEqualTo("测试中学");
    }

    @Test
    void downloadedTemplateUsesSame28HeadersAndCanBeParsed() throws Exception {
        ImportReferenceService references = mock(ImportReferenceService.class);
        when(references.list()).thenReturn(List.of());
        var controller = new StuStudentController(students, references, new ObjectMapper());
        var response = new MockHttpServletResponse();
        try (var auth = mockStatic(StpUtil.class)) {
            auth.when(StpUtil::getLoginIdAsString).thenReturn("test");
            controller.downloadTemplate(null, response);
        }
        try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Row head = book.getSheetAt(0).getRow(0);
            assertThat(head.getLastCellNum()).isEqualTo((short)28);
            for (int i=0;i<28;i++) assertThat(head.getCell(i).getStringCellValue()).isEqualTo(HEADERS.get(i));
            assertThat(book.getNumberOfSheets()).isEqualTo(2);
        }
    }

    @Test
    void reorderedColumnsAreMappedByHeaderNotPosition() throws Exception {
        try (Workbook source = WorkbookFactory.create(new ByteArrayInputStream(excel(sample())));
             Workbook target = new XSSFWorkbook()) {
            Sheet sheet = target.createSheet("学生");
            for (int r=0;r<2;r++) {
                Row row = sheet.createRow(r);
                for(int c=0;c<28;c++) row.createCell(c).setCellValue(source.getSheetAt(0).getRow(r).getCell(27-c).getStringCellValue());
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(); target.write(out);
            assertThat(read(out.toByteArray(), false).getSuccess()).isEqualTo(1);
            assertThat(captured().getStudentNo()).isEqualTo("0020260001");
        }
    }

    @Test
    void excelNativeDateCellIsAccepted() throws Exception {
        try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(excel(sample())))) {
            Row row = book.getSheetAt(0).getRow(1);
            row.removeCell(row.getCell(14));
            Cell date = row.createCell(14, CellType.NUMERIC);
            date.setCellValue(DateUtil.getExcelDate(LocalDate.of(2026,9,1)));
            CellStyle style = book.createCellStyle(); style.setDataFormat(book.createDataFormat().getFormat("yyyy-mm-dd")); date.setCellStyle(style);
            ByteArrayOutputStream out = new ByteArrayOutputStream(); book.write(out);
            assertThat(read(out.toByteArray(), false).getSuccess()).isEqualTo(1);
            assertThat(captured().getEnrollmentDate()).isEqualTo(LocalDate.of(2026,9,1));
        }
    }

    @Test
    void precheckUsesSameValidationAndDoesNotCreateAccounts() {
        var row = sample(); row.setEnrollYear("2025");
        assertThat(read(excel(row), true).getFail()).isEqualTo(1);
        verify(students, never()).createWithCredential(any());
    }

    @Test
    void oldAdmissionHeadersRemainCompatible() {
        StuStudentImport old = new StuStudentImport();
        old.setStudentNo("20260002"); old.setName("旧表学生"); old.setClassName("2026级软件工程1班");
        old.setCollegeName("信息学院"); old.setMajorName("软件工程"); old.setPhone1("13800000000");
        old.setPoliticalStatus("中共预备党员"); old.setTotalScore("500");
        ByteArrayOutputStream out = new ByteArrayOutputStream(); EasyExcel.write(out, StuStudentImport.class).sheet().doWrite(List.of(old));
        assertThat(read(out.toByteArray(), false).getSuccess()).isEqualTo(1);
        StuStudentCreate dto = captured();
        assertThat(dto.getPoliticalStatus()).isEqualTo("中共党员（预备党员）"); assertThat(dto.getEnrollYear()).isEqualTo("2026");
    }

    @Test
    void unknownPoliticalStatusIsReportedPerRow() {
        var row = sample(); row.setPoliticalStatus("未知政治面貌");
        assertThat(read(excel(row), false).getFail()).isEqualTo(1);
        verify(students, never()).createWithCredential(any());
    }

    @Test
    void conflictingOldAndNewHeaderValuesAreNotSilentlyOverwritten() {
        StuStudentImport row = new StuStudentImport(); row.setStudentNo("20260003"); row.setName("测试");
        row.setClassName("2026级软件工程1班"); row.setSchoolClassName("另一个班级");
        ByteArrayOutputStream out = new ByteArrayOutputStream(); EasyExcel.write(out, StuStudentImport.class).sheet().doWrite(List.of(row));
        assertThat(read(out.toByteArray(), false).getFail()).isEqualTo(1);
        verify(students, never()).createWithCredential(any());
    }
    @Test
    void schoolPassportTypeDoesNotUseMainlandIdCardOnlyValidation() {
        var row = sample(); row.setIdType("护照"); row.setIdNumber("E12345678");
        assertThat(read(excel(row), false).getSuccess()).isEqualTo(1);
        assertThat(captured().getIdCard()).isEqualTo("E12345678");
    }

    @Test
    void schoolGradeIsReturnedInMissingClassPrecheckInsteadOfGuessingFromName() {
        var row = sample(); row.setClassName("软件工程新班"); row.setEnrollYear("2026");
        var result = read(excel(row), true);
        assertThat(result.getMissingClasses()).hasSize(1);
        assertThat(result.getMissingClasses().get(0).getGradeSuggestion()).isEqualTo("2026");
        verify(students, never()).createWithCredential(any());
    }

}
