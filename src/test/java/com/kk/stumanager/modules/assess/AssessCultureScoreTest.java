package com.kk.stumanager.modules.assess;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.assess.dto.*;
import com.kk.stumanager.modules.assess.entity.AssessCultureScore;
import com.kk.stumanager.modules.assess.mapper.*;
import com.kk.stumanager.modules.assess.service.impl.AssessServiceImpl;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.*;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssessCultureScoreTest {
    final AssessPuQueryMapper pu = mock(AssessPuQueryMapper.class);
    final AssessCultureScoreMapper culture = mock(AssessCultureScoreMapper.class);
    final StuStudentService students = mock(StuStudentService.class);
    final EduClassService classes = mock(EduClassService.class);
    final SysUserService users = mock(SysUserService.class);
    final AssessServiceImpl service = new AssessServiceImpl(pu, culture, students, classes, users);
    MockedStatic<StpUtil> token;
    final String year = "2026-2027";

    @BeforeEach
    void prepare() {
        token = mockStatic(StpUtil.class);
        token.when(StpUtil::getLoginIdAsLong).thenReturn(100L);
        when(users.findRoleCodes(100L)).thenReturn(List.of("admin"));
        when(pu.findRosterByScope(any(), any(), any())).thenReturn(List.of(row(1), row(2)));
    }
    @AfterEach void close() { token.close(); }

    AssessRosterRow row(long id) {
        var row = new AssessRosterRow(); row.setStudentId(id); row.setStudentNo("2026000" + id);
        row.setStudentName("测试学生" + id); row.setClassId(7L); row.setCollegeId(8L); return row;
    }
    AssessCultureScore value(long id, String score) {
        var value = new AssessCultureScore(); value.setStudentId(id); value.setAcademicYear(year);
        value.setScore(new BigDecimal(score)); return value;
    }
    AssessCultureScoreSaveDTO dto(long id, String score) {
        var dto = new AssessCultureScoreSaveDTO(); dto.setStudentId(id); dto.setAcademicYear(year);
        dto.setScore(new BigDecimal(score)); return dto;
    }
    AssessScoreVO score(long id) {
        var query = new AssessScoreQuery(); query.setAcademicYear(year);
        return service.scorePage(query).getRecords().stream().filter(row -> row.getStudentId() == id).findFirst().orElseThrow();
    }

    @Test
    void finalCultureScoreUsesFortyPercentAndChangesRankingWithoutChangingPu() {
        when(culture.findByStudents(anyString(), anyList())).thenReturn(List.of(value(1,"85.50")));
        var result = score(1);
        assertThat(result.getTotalScore()).isEqualByComparingTo("70.20");
        assertThat(result.getClassRank()).isEqualTo(1);
        assertThat(result.getPuTotal()).isEqualByComparingTo("0");
        var b = result.getDimensions().get(1);
        assertThat(b.getScore()).isEqualByComparingTo("85.50");
        assertThat(b.getWeightedScore()).isEqualByComparingTo("34.20");
        assertThat(b.getPending()).isFalse();
        assertThat(score(2).getDimensions().get(1).getPending()).isTrue();
        when(culture.findByStudents(anyString(), anyList())).thenReturn(List.of(value(1,"85.50"),value(2,"90")));
        assertThat(score(1).getClassRank()).isEqualTo(2);
        assertThat(score(2).getTotalScore()).isEqualByComparingTo("72");
    }

    @Test
    void actualZeroIsNotMissingAndScoresDoNotLeakAcrossYears() {
        when(culture.findByStudents(eq(year), anyList())).thenReturn(List.of(value(1,"0")));
        var query = new AssessScoreQuery(); query.setAcademicYear(year);
        var result = service.scorePage(query).getRecords().get(0);
        assertThat(result.getDimensions().get(1).getPending()).isFalse();
        assertThat(result.getTotalScore()).isEqualByComparingTo("36");
        query.setAcademicYear("2025-2026");
        assertThat(service.scorePage(query).getRecords().get(0).getDimensions().get(1).getPending()).isTrue();
    }

    @Test
    void assignedPermissionWorksForCustomRoleWithinOwnClassOnly() {
        when(users.findRoleCodes(100L)).thenReturn(List.of("custom_assess_role"));
        token.when(() -> StpUtil.hasPermission("assess:culture:edit")).thenReturn(true);
        var me = new StuStudent(); me.setClassId(7L); me.setUserId(100L);
        when(students.findByUserId(100L)).thenReturn(me);
        when(pu.findRosterByScope(isNull(),eq(List.of(7L)),isNull())).thenReturn(List.of(row(1)));
        service.saveCultureScore(dto(1,"88.25"));
        verify(culture).upsert(argThat(score -> score.getStudentId() == 1L && score.getUpdatedBy() == 100L
                && score.getScore().compareTo(new BigDecimal("88.25")) == 0));
        assertThatThrownBy(() -> service.saveCultureScore(dto(2,"90"))).hasMessageContaining("不在可编辑范围");
        verify(culture, times(1)).upsert(any());
    }

    @Test
    void missingStudentClassDoesNotExpandToAllStudents() {
        when(users.findRoleCodes(100L)).thenReturn(List.of("student_admin"));
        token.when(() -> StpUtil.hasPermission("assess:culture:edit")).thenReturn(true);
        assertThatThrownBy(() -> service.saveCultureScore(dto(1,"80"))).hasMessageContaining("不在可编辑范围");
        verifyNoInteractions(culture);
        verify(pu, never()).findRosterByScope(any(),any(),any());
        assertThat(service.scorePage(new AssessScoreQuery()).getRecords()).isEmpty();
        verify(pu, never()).findAcademicYearsByScope(any(),any(),any());
    }

    @Test
    void missingEditPermissionIsRejectedBeforeReadingStudents() {
        token.when(() -> StpUtil.checkPermission("assess:culture:edit")).thenThrow(new BusinessException("无录入权限"));
        assertThatThrownBy(() -> service.saveCultureScore(dto(1,"80"))).hasMessage("无录入权限");
        verifyNoInteractions(culture);
        verify(pu, never()).findRosterByScope(any(),any(),any());
    }

    @Test
    void collegeAndCounselorScopeAreReusedForWriting() {
        when(users.findRoleCodes(100L)).thenReturn(List.of("dean"));
        var me = new SysUser(); me.setCollegeId(8L); when(users.findById(100L)).thenReturn(me);
        when(pu.findRosterByScope(eq(8L),isNull(),isNull())).thenReturn(List.of(row(1)));
        assertThatThrownBy(() -> service.saveCultureScore(dto(2,"80"))).hasMessageContaining("不在可编辑范围");
        service.saveCultureScore(dto(1,"80"));
        when(users.findRoleCodes(100L)).thenReturn(List.of("counselor"));
        when(classes.findClassIdsOrNone(100L)).thenReturn(List.of(7L));
        when(pu.findRosterByScope(isNull(),eq(List.of(7L)),isNull())).thenReturn(List.of(row(1)));
        assertThatThrownBy(() -> service.saveCultureScore(dto(2,"80"))).hasMessageContaining("不在可编辑范围");
        service.saveCultureScore(dto(1,"85"));
        verify(culture,times(2)).upsert(any());
    }

    @Test
    void ordinaryStudentCannotExpandScopeUsingQueryParameters() {
        when(users.findRoleCodes(100L)).thenReturn(List.of("student"));
        var me = new StuStudent(); me.setUserId(100L); me.setClassId(7L);
        when(students.findByUserId(100L)).thenReturn(me);
        when(pu.findRosterByScope(isNull(),isNull(),eq(100L))).thenReturn(List.of(row(1)));
        var query = new AssessScoreQuery(); query.setCollegeId(8L); query.setClassIds(List.of(99L)); query.setUserId(200L);
        assertThat(service.scorePage(query).getRecords()).extracting(AssessScoreVO::getStudentId).containsExactly(1L);
        verify(pu).findRosterByScope(null,null,100L);
    }

    @Test
    void invalidYearNegativeAndExtraDecimalsCannotBeSaved() {
        assertThatThrownBy(() -> service.saveCultureScore(dto(1,"-1"))).hasMessageContaining("非负数");
        assertThatThrownBy(() -> service.saveCultureScore(dto(1,"1.234"))).hasMessageContaining("两位小数");
        var invalid = dto(1,"80"); invalid.setAcademicYear("all");
        assertThatThrownBy(() -> service.saveCultureScore(invalid)).hasMessageContaining("学年格式");
        verifyNoInteractions(culture);
    }

    @Test
    void studentAndCrossModuleScoreUseSameManualScoreAndClassRanking() {
        var me = new StuStudent(); me.setId(1L); me.setUserId(100L); me.setClassId(7L);
        when(students.findByUserId(100L)).thenReturn(me); when(students.findByIdAny(1L)).thenReturn(me);
        var clazz = new EduClassVO(); clazz.setCollegeId(8L); when(classes.findById(7L)).thenReturn(clazz);
        when(culture.findByStudents(eq(year),anyList())).thenReturn(List.of(value(1,"85.50")));
        assertThat(service.myScore(year).getTotalScore()).isEqualByComparingTo("70.20");
        assertThat(service.scoreOf(1L,year).getTotalScore()).isEqualByComparingTo("70.20");
        assertThat(service.scoreOf(1L,year).getClassRank()).isEqualTo(1);
    }
}
