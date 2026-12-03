package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.business.*;
import com.kk.stumanager.modules.ai.security.*;
import com.kk.stumanager.modules.ai.tool.*;
import com.kk.stumanager.modules.assess.service.AssessService;

import org.junit.jupiter.api.*;

import java.time.*;
import java.util.*;

class AiBusinessToolServiceTest {
    final AiBusinessQueryMapper queries = mock(AiBusinessQueryMapper.class);
    final AssessService assessments = mock(AssessService.class);
    final AiBusinessToolService service =
            new AiBusinessToolService(queries, assessments, new AiPayloadPolicy());

    AiAccessContext actor(String... permissions) {
        return new AiAccessContext(
                1L, Set.of("counselor"), Set.of(permissions), null, List.of(7L), false);
    }

    AiBusinessModels.Student student() {
        var s = new AiBusinessModels.Student();
        s.setStudentId(3L);
        s.setStudentNo("20260001");
        s.setStudentName("张三");
        s.setClassName("一班");
        return s;
    }

    @Test
    void studentCannotUseAnyBusinessToolEvenWithAllPermissions() {
        var student =
                new AiAccessContext(
                        1L, Set.of("student", "admin"), Set.of("*"), 9L, List.of(), true);
        assertThat(service.definitions(student)).isEmpty();
        for (String name : AiBusinessToolService.LABELS.keySet())
            assertThatThrownBy(() -> service.execute(name, Map.of(), student))
                    .hasMessageContaining("无权");
        verifyNoInteractions(queries, assessments);
    }

    @Test
    void rejectsModelSuppliedScopeAndOversizedPage() {
        assertThatThrownBy(
                        () ->
                                service.execute(
                                        "query_leave_records",
                                        Map.of("collegeId", 8),
                                        actor("leave:approve")))
                .hasMessageContaining("不允许");
        assertThatThrownBy(
                        () ->
                                service.execute(
                                        "query_leave_records",
                                        Map.of("page", 51),
                                        actor("leave:approve")))
                .hasMessageContaining("页码");
        verifyNoInteractions(queries);
    }

    @Test
    void scopedLeaveQueryPreservesOriginalText() {
        var row = new AiBusinessModels.Leave();
        row.setStudentNo("20260001");
        row.setStudentName("张三");
        row.setReason("因病请假，电话13800138000");
        row.setStatus(3);
        when(queries.leaves(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(row));
        var result =
                service.execute(
                        "query_leave_records",
                        Map.of("from", "2026-12-01", "to", "2026-12-01", "status", 3),
                        actor("leave:approve"));
        assertThat(result.json())
                .contains("因病请假", "BUSINESS_SYSTEM", "20260001")
                .contains("13800138000");
        verify(queries)
                .leaves(
                        eq(new AiBusinessModels.Scope(false, null, List.of(7L))),
                        isNull(),
                        eq(LocalDateTime.of(2026, 12, 1, 0, 0)),
                        eq(LocalDateTime.of(2026, 12, 2, 0, 0)),
                        eq(3),
                        eq(0),
                        eq(21));
    }

    @Test
    void noMatchDoesNotInvokeAssessment() {
        assertThatThrownBy(
                        () ->
                                service.execute(
                                        "query_assessment",
                                        Map.of("studentNo", "20260001"),
                                        actor("assess:result:list")))
                .hasMessageContaining("不存在或不在职责");
        verifyNoInteractions(assessments);
    }

    @Test
    void reviewDoesNotExpandCrossModulePermissions() {
        var app = new AiBusinessModels.Application();
        app.setStudentNo("20260001");
        app.setAcademicYear("2026-2027");
        app.setStatus(0);
        when(queries.aidApplication(any(), eq(2L))).thenReturn(app);
        var result =
                service.execute(
                        "check_application_eligibility",
                        Map.of("applicationType", "aid", "applicationId", 2),
                        actor("aid:review:add"));
        assertThat(result.json()).contains("NOT_AUTHORIZED", "NEEDS_MANUAL_REVIEW");
        verify(queries, never()).disciplines(any(), any(), any(), anyInt(), anyInt());
        verifyNoInteractions(assessments);
    }

    @Test
    void basicIdentityDoesNotExposeDormUntilRequested() {
        var s = student();
        s.setBuildingName("3号楼");
        s.setRoomNo("401");
        when(queries.student(any(), anyString())).thenReturn(s);
        assertThat(
                        service.execute(
                                        "query_student_basic",
                                        Map.of("studentNo", "20260001"),
                                        actor("system:student:list"))
                                .json())
                .doesNotContain("buildingName", "401", "studentId");
        assertThat(
                        service.execute(
                                        "query_student_dorm",
                                        Map.of("studentNo", "20260001"),
                                        actor("system:student:list"))
                                .json())
                .contains("3号楼", "401");
    }

    @Test
    void applicationIdCannotCrossTypeOrReviewerStage() {
        assertThatThrownBy(
                        () ->
                                service.execute(
                                        "check_application_eligibility",
                                        Map.of("applicationType", "aid", "applicationId", 1),
                                        actor("award:review:level1")))
                .hasMessageContaining("无权");
        var app = new AiBusinessModels.Application();
        app.setStatus(1);
        when(queries.awardApplication(any(), eq(1L))).thenReturn(app);
        assertThatThrownBy(
                        () ->
                                service.execute(
                                        "check_application_eligibility",
                                        Map.of("applicationType", "award", "applicationId", 1),
                                        actor("award:review:level1")))
                .hasMessageContaining("评审职责阶段");
    }

    @Test
    void studentNumberResemblingPhoneRequiresScopedDatabaseVerification() {
        var student = student();
        student.setStudentNo("13800138000");
        when(queries.student(any(), eq("13800138000"))).thenReturn(student);
        assertThat(service.verifiedInputNumbers("查询学号13800138000的请假", actor("leave:approve")))
                .containsExactly("13800138000");
        clearInvocations(queries);
        var publicActor =
                new AiAccessContext(1L, Set.of("student"), Set.of("*"), null, List.of(), true);
        assertThat(service.verifiedInputNumbers("学号13800138000", publicActor)).isEmpty();
        verifyNoInteractions(queries);
    }

    @Test
    void customReviewersCannotUseAnotherModuleCollegeWideScope() {
        var app = new AiBusinessModels.Application();
        app.setStudentNo("20260001");
        app.setAcademicYear("2026-2027");
        app.setStatus(0);
        when(queries.aidApplication(any(), eq(2L))).thenReturn(app);
        var custom =
                new AiAccessContext(
                        8L,
                        Set.of("custom_aid_reviewer"),
                        Set.of("aid:review:add"),
                        9L,
                        List.of(),
                        false);
        var result =
                service.execute(
                        "check_application_eligibility",
                        Map.of("applicationType", "aid", "applicationId", 2),
                        custom);
        assertThat(result.json()).contains("NOT_AUTHORIZED");
        verify(queries)
                .aidApplication(eq(new AiBusinessModels.Scope(false, 9L, List.of(), null)), eq(2L));
        verify(queries, never()).effectiveDisciplineCount(any(), any());
        verify(queries, never()).awards(any(), any(), any(), anyInt(), anyInt());
        verifyNoInteractions(assessments);
    }

    @Test
    void secondLevelReviewerCannotCheckFirstLevelApplication() {
        var app = new AiBusinessModels.Application();
        app.setStudentNo("20260001");
        app.setAcademicYear("2026-2027");
        app.setStatus(0);
        when(queries.awardApplication(any(), eq(7L))).thenReturn(app);
        assertThatThrownBy(
                        () ->
                                service.execute(
                                        "check_application_eligibility",
                                        Map.of("applicationType", "award", "applicationId", 7),
                                        actor("award:review:level2")))
                .hasMessageContaining("当前的评审职责阶段");
        verify(queries).awardApplication(any(), eq(7L));
        verify(queries, never()).disciplines(any(), any(), any(), anyInt(), anyInt());
        verifyNoInteractions(assessments);
    }
    @Test void customAwardReviewerUsesAwardCollegeScopeForLookupAndRecords() {
        var reviewer=new AiAccessContext(8L,Set.of("custom_reviewer"),
            Set.of("award:item:list","award:review:level2"),9L,List.of(),false);
        var scope=new AiBusinessModels.Scope(false,9L,List.of());
        when(queries.student(scope,"20260001")).thenReturn(student());
        when(queries.awards(scope,"20260001",null,0,21)).thenReturn(List.of());
        assertThat(service.execute("query_award_records",Map.of("studentNo","20260001"),reviewer).json()).contains("NO_RECORDS");
        verify(queries).student(scope,"20260001");verify(queries).awards(scope,"20260001",null,0,21);
    }
    @Test void customAwardReviewerCannotQueryOutsideCollegeScope() {
        var reviewer=new AiAccessContext(8L,Set.of("custom_reviewer"),
            Set.of("award:item:list","award:review:level2"),9L,List.of(),false);
        assertThatThrownBy(()->service.execute("query_award_records",Map.of("studentNo","20269999"),reviewer))
            .hasMessageContaining("不在职责范围");
        verify(queries,never()).awards(any(),any(),any(),anyInt(),anyInt());
    }
}
