package com.kk.stumanager.modules.party.service;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.file.config.FileStorageProperties;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.entity.*;
import com.kk.stumanager.modules.party.mapper.*;
import com.kk.stumanager.modules.party.service.impl.PartyServiceImpl;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.*;
import com.kk.stumanager.modules.system.service.*;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PartyPoliticalStatusSyncTest {
    private final PartyProfileMapper profiles = mock(PartyProfileMapper.class);
    private final PartyProcessMapper processes = mock(PartyProcessMapper.class);
    private final PartyDevStepMapper steps = mock(PartyDevStepMapper.class);
    private final PartyDevMaterialMapper materials = mock(PartyDevMaterialMapper.class);
    private final StuStudentService students = mock(StuStudentService.class);
    private final SysUserService users = mock(SysUserService.class);
    private final SysMessageService messages = mock(SysMessageService.class);
    private final PartyServiceImpl service = new PartyServiceImpl(profiles, processes, steps, materials, students,
            mock(EduClassService.class), mock(EduCollegeService.class), users, mock(SysMenuService.class), messages,
            new FileStorageProperties());

    private MockedStatic<StpUtil> login() {
        var auth = mockStatic(StpUtil.class);
        auth.when(StpUtil::getLoginIdAsLong).thenReturn(99L);
        when(users.findRoleCodes(99L)).thenReturn(List.of("admin"));
        return auth;
    }

    private void prepare(int stage) {
        PartyProfile profile = new PartyProfile(); profile.setId(1L); profile.setStudentId(10L);
        profile.setProfileType(1); profile.setDeleted(0);
        when(profiles.findByIdAny(1L)).thenReturn(profile);
        StuStudent student = new StuStudent(); student.setId(10L); student.setUserId(20L);
        student.setClassId(3L); student.setDeleted(0); student.setPoliticalStatus("共青团员");
        when(students.findByIdAny(10L)).thenReturn(student);
        PartyProcess current = new PartyProcess(); current.setId(100L); current.setStudentId(10L);
        current.setStage(stage); current.setStageStatus(1);
        when(processes.findCurrentByStudent(10L)).thenReturn(current);
        when(steps.findAllNotDeleted()).thenReturn(List.of());
        when(materials.findActiveByProfileIds(List.of(1L))).thenReturn(List.of());
        when(processes.updateAdvance(eq(100L), any(), eq(99L), isNull())).thenReturn(1);
    }

    @Test
    void acceptingStageDoesNotPrematurelyMakeApplicantPartyMember() {
        prepare(3);
        try (var ignored = login()) { service.advance(1L); }
        verify(processes).insert(argThat(p -> p.getStage() == 4));
        verify(students, never()).syncPartyPoliticalStatus(anyLong(), anyBoolean());
    }

    @Test
    void acceptanceCompletedSynchronizesProbationaryMemberAfterCasAndNextStage() {
        prepare(4);
        try (var ignored = login()) { service.advance(1L); }
        var order = inOrder(processes, students, messages);
        order.verify(students).findByIdAny(10L);
        order.verify(processes).findCurrentByStudent(10L);
        order.verify(processes).updateAdvance(eq(100L), any(), eq(99L), isNull());
        order.verify(processes).insert(argThat(p -> p.getStage() == 5));
        order.verify(students).syncPartyPoliticalStatus(10L, false);
        order.verify(messages).sendMessage(eq(20L), anyString(), anyString());
    }

    @Test
    void finalStageSynchronizesFullMemberWithoutCreatingStageSix() {
        prepare(5);
        try (var ignored = login()) { service.advance(1L); }
        verify(students).syncPartyPoliticalStatus(10L, true);
        verify(processes, never()).insert(any());
    }

    @Test
    void losingConcurrentAdvanceNeverSynchronizesOrSendsSuccess() {
        prepare(4); when(processes.updateAdvance(eq(100L), any(), eq(99L), isNull())).thenReturn(0);
        try (var ignored = login()) {
            assertThatThrownBy(() -> service.advance(1L)).isInstanceOf(BusinessException.class);
        }
        verify(students, never()).syncPartyPoliticalStatus(anyLong(), anyBoolean());
        verifyNoInteractions(messages);
    }

    @Test
    void unapprovedRequiredMaterialsCannotChangePoliticalStatus() {
        prepare(4);
        PartyDevStep step = new PartyDevStep(); step.setId(1); step.setStage(4); step.setRequired(1); step.setStepName("接收材料");
        when(steps.findAllNotDeleted()).thenReturn(List.of(step));
        try (var ignored = login()) {
            assertThatThrownBy(() -> service.advance(1L)).isInstanceOf(BusinessException.class);
        }
        verify(students, never()).syncPartyPoliticalStatus(anyLong(), anyBoolean());
        verify(processes, never()).updateAdvance(anyLong(), any(), anyLong(), any());
    }

    @Test
    void backfilledProbationaryStudentProfileSynchronizesImmediately() {
        prepare(1);
        PartyProfileCreate dto = new PartyProfileCreate(); dto.setPersonType(2); dto.setStudentId(10L);
        dto.setProfileType(1); dto.setCurrentStage(5);
        try (var ignored = login()) { service.createProfile(dto); }
        verify(students).syncPartyPoliticalStatus(10L, false);
    }

    @Test
    void backfilledFullMemberStudentProfileSynchronizesWithoutFlowRow() {
        prepare(1);
        PartyProfileCreate dto = new PartyProfileCreate(); dto.setPersonType(2); dto.setStudentId(10L);
        dto.setProfileType(1); dto.setCurrentStage(6);
        try (var ignored = login()) { service.createProfile(dto); }
        verify(students).syncPartyPoliticalStatus(10L, true);
        verify(processes, never()).insert(any());
    }

    @Test
    void studentCannotBypassExistingAdvancePermissionsToGetPartyIdentity() {
        prepare(4);
        try (var ignored = login()) {
            when(users.findRoleCodes(99L)).thenReturn(List.of("student"));
            assertThatThrownBy(() -> service.advance(1L)).isInstanceOf(BusinessException.class);
        }
        verify(students, never()).syncPartyPoliticalStatus(anyLong(), anyBoolean());
    }
}
