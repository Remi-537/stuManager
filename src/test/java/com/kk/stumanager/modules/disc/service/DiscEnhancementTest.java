package com.kk.stumanager.modules.disc.service;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.disc.dto.*;
import com.kk.stumanager.modules.disc.entity.*;
import com.kk.stumanager.modules.disc.mapper.*;
import com.kk.stumanager.modules.disc.service.impl.DiscServiceImpl;
import com.kk.stumanager.modules.disc.vo.DiscCaseVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.*;
import com.kk.stumanager.modules.system.service.*;
import jakarta.validation.Validation;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiscEnhancementTest {
    @Mock DiscCaseMapper cases;
    @Mock DiscDecisionMapper decisions;
    @Mock DiscAppealMapper appeals;
    @Mock DiscRemoveMapper removes;
    @Mock StuStudentService students;
    @Mock EduClassService classes;
    @Mock SysUserService users;
    @Mock SysMessageService messages;
    @InjectMocks DiscServiceImpl service;

    @Test
    void noPenaltyAllowsNoDocumentButRealPenaltyRequiresOne() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var dto = new DiscDecisionCreate();
            dto.setDiscLevel(0);
            dto.setDecisionDate(LocalDate.now());
            assertThat(factory.getValidator().validate(dto)).isEmpty();
            dto.setDiscLevel(1);
            assertThat(factory.getValidator().validate(dto)).isNotEmpty();
            dto.setDecisionNo("校学字1号");
            assertThat(factory.getValidator().validate(dto)).isEmpty();
            dto.setDiscLevel(-1);
            assertThat(factory.getValidator().validate(dto)).isNotEmpty();
        }
    }

    @Test
    void noPenaltyCompletesCaseWithoutDocumentOrPeriod() {
        try (var login = mockStatic(StpUtil.class)) {
            login.when(StpUtil::getLoginIdAsLong).thenReturn(1L);
            when(users.findRoleCodes(1L)).thenReturn(List.of("admin"));
            var event = new DiscCase();
            event.setStatus(0);
            event.setStudentId(2L);
            when(cases.findByIdAny(3L)).thenReturn(event);
            var student = new StuStudent();
            student.setUserId(4L);
            when(students.findByIdAny(2L)).thenReturn(student);
            when(cases.updateStatusIf(3L, 0, 2)).thenReturn(1);
            var dto = new DiscDecisionCreate();
            dto.setDiscLevel(0);
            dto.setDecisionDate(LocalDate.now());
            dto.setDecisionNo("不应保留");
            dto.setValidPeriod(12);
            service.createDecision(3L, dto);
            var saved = ArgumentCaptor.forClass(DiscDecision.class);
            verify(decisions).insert(saved.capture());
            assertThat(saved.getValue().getDiscLevel()).isZero();
            assertThat(saved.getValue().getDecisionNo()).isNull();
            assertThat(saved.getValue().getValidPeriod()).isNull();
            assertThat(saved.getValue().getStatus()).isEqualTo(DiscStatus.EFFECTIVE.getCode());
            verify(messages).sendMessage(eq(4L), eq("违纪处理结果"), contains("已生效并计入评奖资格校验"));
            event.setStatus(2);
            assertThatThrownBy(() -> service.createDecision(3L, dto)).isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void noPenaltyCanEnterAppealAndRemovalWorkflow() {
        try (var login = mockStatic(StpUtil.class)) {
            login.when(StpUtil::getLoginIdAsLong).thenReturn(1L);
            var decision = new DiscDecision();
            decision.setId(3L);
            decision.setStudentId(7L);
            decision.setDiscLevel(0);
            decision.setStatus(DiscStatus.EFFECTIVE.getCode());
            when(decisions.findById(3L)).thenReturn(decision);
            var student = new StuStudent();
            student.setId(7L);
            when(students.findByUserId(1L)).thenReturn(student);
            var appeal = new DiscAppealCreate();
            appeal.setDecisionId(3L);
            var remove = new DiscRemoveCreate();
            remove.setDecisionId(3L);
            service.appeal(appeal);
            service.removeApply(remove);
            verify(appeals).insert(argThat(row -> row.getStudentId().equals(7L) && row.getDecisionId().equals(3L)));
            verify(removes).insert(argThat(row -> row.getStudentId().equals(7L) && row.getDecisionId().equals(3L)));
            decision.setStatus(DiscStatus.REMOVED.getCode());
            assertThatThrownBy(() -> service.appeal(appeal)).isInstanceOf(BusinessException.class);
            assertThatThrownBy(() -> service.removeApply(remove)).isInstanceOf(BusinessException.class);
        }
    }

    @Test
    void mapperPersistsEffectiveStatusAndCountsAllEffectiveLevels() throws Exception {
        var config = new org.apache.ibatis.session.Configuration();
        config.getTypeAliasRegistry().registerAlias("DiscDecision", DiscDecision.class);
        String resource = "mapper/disc/DiscDecisionMapper.xml";
        try (var input = getClass().getClassLoader().getResourceAsStream(resource)) {
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        String namespace = DiscDecisionMapper.class.getName();
        var decision = new DiscDecision();
        decision.setDiscLevel(0);
        decision.setStatus(DiscStatus.EFFECTIVE.getCode());
        var insert = config.getMappedStatement(namespace + ".insert").getBoundSql(decision);
        assertThat(insert.getParameterMappings()).extracting(org.apache.ibatis.mapping.ParameterMapping::getProperty)
                .contains("status");
        var count = config.getMappedStatement(namespace + ".countActiveByStudent").getBoundSql(java.util.Map.of("studentId", 7L));
        assertThat(count.getSql()).contains("status = 1").doesNotContain("disc_level");
    }

    @Test
    void exportIgnoresPaginationAndEnforcesStudentScope() throws Exception {
        try (var login = mockStatic(StpUtil.class)) {
            login.when(StpUtil::getLoginIdAsLong).thenReturn(1L);
            when(users.findRoleCodes(1L)).thenReturn(List.of("student"));
            var student = new StuStudent();
            student.setId(7L);
            when(students.findByUserId(1L)).thenReturn(student);
            var row = new DiscCaseVO();
            row.setId(9L);
            row.setStudentName("测试学生");
            row.setDescription("违规记录");
            row.setStatus(2);
            row.setDiscLevel(0);
            row.setDecisionStatus(1);
            when(cases.findByQuery(any())).thenReturn(List.of(row));
            var query = new DiscCaseQuery();
            query.setKeyword("测试");
            query.setStatus(2);
            query.setPageNum(20);
            query.setPageSize(1);
            query.setUserId(999L);
            query.setCollegeId(999L);
            byte[] data = service.exportCases(query);
            var captured = ArgumentCaptor.forClass(DiscCaseQuery.class);
            verify(cases).findByQuery(captured.capture());
            assertThat(captured.getValue().getPageSize()).isNull();
            assertThat(captured.getValue().getUserId()).isEqualTo(7L);
            assertThat(captured.getValue().getCollegeId()).isNull();
            assertThat(captured.getValue().getKeyword()).isEqualTo("测试");
            assertThat(captured.getValue().getStatus()).isEqualTo(2);
            try (var book = new XSSFWorkbook(new ByteArrayInputStream(data))) {
                var sheet = book.getSheetAt(0);
                assertThat(sheet.getLastRowNum()).isEqualTo(1);
                assertThat(sheet.getRow(1).getCell(7).getStringCellValue()).isEqualTo("已处理（无处分）");
                assertThat(sheet.getRow(1).getCell(8).getStringCellValue()).isEqualTo("无");
                assertThat(sheet.getRow(1).getCell(10).getStringCellValue()).isEqualTo("已生效");
            }
        }
    }
}
