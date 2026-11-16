package com.kk.stumanager.modules.award.service;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.entity.AwardApplication;
import com.kk.stumanager.modules.award.entity.AwardItem;
import com.kk.stumanager.modules.award.mapper.AwardApplicationMapper;
import com.kk.stumanager.modules.award.mapper.AwardItemMapper;
import com.kk.stumanager.modules.award.mapper.AwardReviewMapper;
import com.kk.stumanager.modules.award.service.impl.AwardServiceImpl;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AwardReviewQuotaTest {
    private final AwardItemMapper items = mock(AwardItemMapper.class);
    private final AwardApplicationMapper applications = mock(AwardApplicationMapper.class);
    private final AwardReviewMapper reviews = mock(AwardReviewMapper.class);
    private final SysUserService users = mock(SysUserService.class);
    private final SysMessageService messages = mock(SysMessageService.class);
    private final AwardServiceImpl service = new AwardServiceImpl(items, applications, reviews,
            mock(StuStudentService.class), mock(EduClassService.class), users, messages);

    private AwardReviewCreate prepare(int quota) {
        AwardApplication app = new AwardApplication();
        app.setId(10L); app.setItemId(1L); app.setStatus(1); app.setStudentId(20L);
        when(applications.findByIdAny(10L)).thenReturn(app);
        AwardItem item = new AwardItem();
        item.setId(1L); item.setStatus(2); item.setQuota(quota);
        when(items.findByIdForUpdate(1L)).thenReturn(item);
        when(users.findRoleCodes(99L)).thenReturn(List.of("admin"));
        AwardReviewCreate dto = new AwardReviewCreate();
        dto.setApplicationId(10L); dto.setResult(1);
        return dto;
    }

    private MockedStatic<StpUtil> login() {
        MockedStatic<StpUtil> login = mockStatic(StpUtil.class);
        login.when(StpUtil::getLoginIdAsLong).thenReturn(99L);
        login.when(() -> StpUtil.hasPermission("award:review:level2")).thenReturn(true);
        return login;
    }

    @Test
    void locksParentBeforeCurrentReadAndWritesApplicationOnlyOnce() {
        AwardReviewCreate dto = prepare(1);
        when(applications.findApprovedIdsForUpdate(1L)).thenReturn(List.of());
        when(applications.updateStatusIf(10L, 1, 2, null)).thenReturn(1);
        try (var ignored = login()) { service.review(dto); }
        var order = inOrder(items, applications, reviews);
        order.verify(applications).findByIdAny(10L);
        order.verify(items).findByIdForUpdate(1L);
        order.verify(applications).findApprovedIdsForUpdate(1L);
        order.verify(applications).updateStatusIf(10L, 1, 2, null);
        order.verify(reviews).insert(any());
        verify(applications, never()).countApproved(anyLong());
    }

    @Test
    void fullQuotaRejectsEvenIfOldSnapshotWouldHaveReportedZero() {
        AwardReviewCreate dto = prepare(1);
        when(applications.countApproved(1L)).thenReturn(0);
        when(applications.findApprovedIdsForUpdate(1L)).thenReturn(List.of(9L));
        try (var ignored = login()) {
            assertThatThrownBy(() -> service.review(dto))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("名额已满");
        }
        verify(applications, never()).updateStatusIf(anyLong(), anyInt(), anyInt(), any());
        verifyNoInteractions(reviews, messages);
    }

    @Test
    void concurrentStateChangeDoesNotCreateReviewOrNotification() {
        AwardReviewCreate dto = prepare(1);
        when(applications.findApprovedIdsForUpdate(1L)).thenReturn(List.of());
        when(applications.updateStatusIf(10L, 1, 2, null)).thenReturn(0);
        try (var ignored = login()) {
            assertThatThrownBy(() -> service.review(dto)).hasMessageContaining("已被处理");
        }
        verifyNoInteractions(reviews, messages);
    }
}
