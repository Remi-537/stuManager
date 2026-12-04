package com.kk.stumanager.modules.pu.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.client.AiVisionClient;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.file.storage.StoredFile;
import com.kk.stumanager.modules.pu.entity.*;
import com.kk.stumanager.modules.pu.mapper.*;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.*;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;

class PuImportRecognitionTest {
    final PuImportMapper imports = mock(PuImportMapper.class);
    final PuImportCategoryMapper categories = mock(PuImportCategoryMapper.class);
    final AiProviderService providers = mock(AiProviderService.class);
    final AiVisionClient vision = mock(AiVisionClient.class);
    final FileService files = mock(FileService.class);
    final StuStudentService students = mock(StuStudentService.class);
    final SysUserService users = mock(SysUserService.class);
    final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    final PuImportServiceImpl service = new PuImportServiceImpl(imports, categories, files, providers, vision,
            students, mock(EduClassService.class), users, mock(ThreadPoolTaskExecutor.class), transactions);
    final AiProvider provider = new AiProvider();
    final PuImport record = new PuImport();

    @BeforeEach
    void prepare() {
        record.setId(1L); record.setStudentId(10L); record.setAcademicYear("2026-2027");
        record.setFileUrl("/file/view/pu.png"); record.setStatus(PuImportStatus.RECOGNIZING);
        when(imports.claimForRecognition(1L)).thenReturn(1);
        when(imports.findById(1L)).thenReturn(record);
        when(providers.findVisionProvider()).thenReturn(provider);
        when(files.readByUrl(record.getFileUrl())).thenReturn(new StoredFile("pu.png", "image/png", new byte[]{1}));
        var student = new StuStudent(); student.setId(10L); student.setUserId(20L); student.setName("测试学生");
        when(students.findByIdAny(10L)).thenReturn(student);
        when(transactions.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(imports.finishRecognition(any())).thenReturn(1);
    }

    String result(String total) {
        return "{\"academicYear\":\"2026-2027\",\"studentName\":\"测试学生\",\"totalScore\":" + total + ",\"categories\":[]}";
    }

    @Test
    void modelFailureAndInvalidOutputNeverBecomeReviewable() {
        for (String raw : List.of("识别失败", result("null"), result("10"))) {
            clearInvocations(imports, categories);
            when(vision.recognize(eq(provider), any(), anyString(), anyString())).thenReturn(raw);
            service.recognize(1L);
            verify(imports).failRecognition(argThat(patch -> patch.getErrorMessage() != null));
            verify(imports, never()).finishRecognition(any());
            verifyNoInteractions(categories);
        }
    }

    @Test
    void upstreamExceptionAndMissingProviderNeverEnterReview() {
        when(vision.recognize(eq(provider), any(), anyString(), anyString())).thenThrow(new BusinessException("模型识别失败"));
        service.recognize(1L);
        verify(imports).failRecognition(argThat(patch -> patch.getErrorMessage().contains("模型识别失败")));
        verify(imports, never()).finishRecognition(any());
        clearInvocations(imports);
        when(providers.findVisionProvider()).thenReturn(null);
        service.recognize(1L);
        verify(imports).failRecognition(any());
        verify(imports, never()).finishRecognition(any());
    }

    @Test
    void validZeroScoreCanEnterReviewWithoutChangingExistingRules() {
        when(vision.recognize(eq(provider), any(), anyString(), anyString())).thenReturn(result("0"));
        service.recognize(1L);
        verify(imports).finishRecognition(any());
        verify(categories).insertBatch(argThat(rows -> rows.size() == 9));
        verify(imports, never()).failRecognition(any());
    }

    @Test
    void failedRecordCannotBeApprovedOrRejectedEvenByAdministrator() {
        record.setStatus(PuImportStatus.FAILED);
        when(users.findRoleCodes(100L)).thenReturn(List.of("admin"));
        try (var token = mockStatic(StpUtil.class)) {
            token.when(StpUtil::getLoginIdAsLong).thenReturn(100L);
            assertThatThrownBy(() -> service.approve(1L, null)).hasMessageContaining("不是待审核");
            assertThatThrownBy(() -> service.reject(1L, "测试驳回")).hasMessageContaining("不是待审核");
        }
        verify(imports, never()).approve(any(), any(), any());
        verify(imports, never()).reject(any(), any(), any());
        verify(imports, never()).replaceActive(any(), any());
    }
}
