package com.kk.stumanager.modules.award.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.activity.entity.ActPuLedger;
import com.kk.stumanager.modules.activity.mapper.ActPuLedgerMapper;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.entity.AwardApplication;
import com.kk.stumanager.modules.award.entity.AwardApplicationStatus;
import com.kk.stumanager.modules.award.mapper.AwardApplicationMapper;
import com.kk.stumanager.modules.award.vo.AwardEligibilityVO;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 评奖评优核心闭环测试。
 *
 * 覆盖：发布 → 学生资格自检/报名 → 辅导员一审 → 二级审核 → 名额拦截 → 驳回重提。
 */
@SpringBootTest
@Transactional
@DisplayName("评奖评优核心闭环测试")
class AwardServiceTest {

    private static final Long CLASS_ID = 1L;
    private static final Long COLLEGE_ID = 1L;
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final AtomicLong SOURCE_ID = new AtomicLong(8_000_000L);

    @Autowired private AwardService awardService;
    @Autowired private AwardApplicationMapper applicationMapper;
    @Autowired private ActPuLedgerMapper puLedgerMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;

    @BeforeEach
    void initSaContext() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginByUsername("admin");
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    @Test
    @DisplayName("发布→报名→辅导员一审→二级审核 全链路通过，并写入快照")
    void applyAndTwoLevelReview_shouldPass() {
        Long itemId = createPublishedItem(0);
        Long studentId = createStudent("一等奖学生", "12.5");
        loginStudent(studentId);

        AwardEligibilityVO eligibility = awardService.eligibility(itemId);
        assertThat(eligibility.isEligible()).isTrue();
        assertThat(eligibility.getLines()).isNotEmpty();
        assertThat(eligibility.isHasActiveDiscipline()).isFalse();

        AwardApplicationCreate apply = new AwardApplicationCreate();
        apply.setItemId(itemId);
        apply.setApplyReason("成绩优异");
        Long appId = awardService.apply(apply);

        AwardApplication app = applicationMapper.findByIdAny(appId);
        assertThat(app.getStatus()).isEqualTo(AwardApplicationStatus.PENDING.getCode());
        assertThat(app.getPuSnapshot()).isEqualByComparingTo("12.5");
        assertThat(app.getApplyReason()).isEqualTo("成绩优异");

        startReview(itemId);
        loginByUsername("counselor");
        review(appId, 1, "同意推荐");

        loginByUsername("admin");
        review(appId, 1, "审定通过");

        assertThat(applicationMapper.findByIdAny(appId).getStatus())
                .isEqualTo(AwardApplicationStatus.APPROVED.getCode());
        assertThat(awardService.approvedCount(itemId)).isEqualTo(1);
    }

    @Test
    @DisplayName("重复报名返回 400；驳回后可修改理由重提并刷新快照")
    void duplicateApplyAndResubmit_shouldWork() {
        Long itemId = createPublishedItem(0);
        Long studentId = createStudent("重提学生", "3.0");
        loginStudent(studentId);

        AwardApplicationCreate apply = new AwardApplicationCreate();
        apply.setItemId(itemId);
        apply.setApplyReason("第一次理由");
        Long appId = awardService.apply(apply);

        assertThatThrownBy(() -> awardService.apply(apply))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请勿重复提交");

        startReview(itemId);
        loginByUsername("counselor");
        review(appId, 0, "材料不完整");

        loginStudent(studentId);
        AwardApplicationCreate retry = new AwardApplicationCreate();
        retry.setItemId(itemId);
        retry.setApplyReason("补充材料后重新提交");
        awardService.apply(retry);

        AwardApplication app = applicationMapper.findByIdAny(appId);
        assertThat(app.getStatus()).isEqualTo(AwardApplicationStatus.PENDING.getCode());
        assertThat(app.getApplyReason()).isEqualTo("补充材料后重新提交");
    }

    @Test
    @DisplayName("名额已满时二级审核通过被拦截")
    void quotaFull_shouldBlockSecondApproval() {
        Long itemId = createPublishedItem(1);
        Long first = createStudent("名额甲", "6.0");
        Long second = createStudent("名额乙", "7.0");

        Long firstApp = applyAsStudent(first, itemId);
        Long secondApp = applyAsStudent(second, itemId);
        startReview(itemId);

        loginByUsername("counselor");
        review(firstApp, 1, "同意");
        loginByUsername("admin");
        review(firstApp, 1, "通过");

        loginByUsername("counselor");
        review(secondApp, 1, "同意");
        loginByUsername("admin");

        assertThatThrownBy(() -> review(secondApp, 1, "通过"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("名额已满");
    }

    @Test
    @DisplayName("PU 未达门槛时资格自检不通过且报名被拒")
    void eligibilityPuThreshold_shouldBlockApply() {
        AwardItemCreate dto = baseItem(0);
        dto.setMinPu(new BigDecimal("8"));
        Long itemId = createPublishedItem(dto);

        Long studentId = createStudent("PU不足学生", "2.0");
        loginStudent(studentId);

        AwardEligibilityVO eligibility = awardService.eligibility(itemId);
        assertThat(eligibility.isEligible()).isFalse();
        assertThat(eligibility.getLines())
                .anyMatch(line -> "PU".equals(line.getCode()) && !line.isPass());

        AwardApplicationCreate apply = new AwardApplicationCreate();
        apply.setItemId(itemId);
        assertThatThrownBy(() -> awardService.apply(apply))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不满足申报资格");
    }

    // ==================== 私有助手 ====================

    private Long createPublishedItem(int quota) {
        return createPublishedItem(baseItem(quota));
    }

    private Long createPublishedItem(AwardItemCreate dto) {
        loginByUsername("admin");
        Long itemId = awardService.createItem(dto);
        awardService.publishItem(itemId);
        return itemId;
    }

    private void startReview(Long itemId) {
        loginByUsername("admin");
        awardService.startReview(itemId);
    }

    private AwardItemCreate baseItem(int quota) {
        LocalDateTime now = LocalDateTime.now();
        AwardItemCreate dto = new AwardItemCreate();
        dto.setItemName("测试奖学金" + SEQ.incrementAndGet());
        dto.setItemType(1);
        dto.setAcademicYear(currentAcademicYear());
        dto.setQuota(quota);
        dto.setAmount(new BigDecimal("1000"));
        dto.setApplyStart(now.minusHours(1));
        dto.setApplyEnd(now.plusDays(1));
        dto.setRequireNoDiscipline(0);
        dto.setCollegeId(COLLEGE_ID);
        return dto;
    }

    private Long createStudent(String name, String pu) {
        loginByUsername("admin");
        String studentNo = "AWD" + System.currentTimeMillis() + SEQ.incrementAndGet();
        StuStudentCreate dto = new StuStudentCreate();
        dto.setStudentNo(studentNo);
        dto.setName(name);
        dto.setGender(1);
        dto.setClassId(CLASS_ID);
        dto.setEnrollYear("2025");
        Long studentId = stuStudentService.create(dto);
        insertIssuedPu(studentId, pu);
        return studentId;
    }

    private Long applyAsStudent(Long studentId, Long itemId) {
        loginStudent(studentId);
        AwardApplicationCreate apply = new AwardApplicationCreate();
        apply.setItemId(itemId);
        apply.setApplyReason("申请理由");
        return awardService.apply(apply);
    }

    private void review(Long applicationId, int result, String opinion) {
        AwardReviewCreate dto = new AwardReviewCreate();
        dto.setApplicationId(applicationId);
        dto.setResult(result);
        dto.setOpinion(opinion);
        awardService.review(dto);
    }

    private void insertIssuedPu(Long studentId, String score) {
        ActPuLedger ledger = new ActPuLedger();
        ledger.setStudentId(studentId);
        ledger.setSourceType(1);
        ledger.setSourceId(SOURCE_ID.incrementAndGet());
        ledger.setPuScore(new BigDecimal(score));
        ledger.setStatus(1);
        ledger.setOccurDate(LocalDate.now());
        ledger.setAcademicYear(currentAcademicYear());
        ledger.setPuCategory(4);
        ledger.setMappingVersion("V2");
        ledger.setMappingStatus(1);
        ledger.setSnapshotTime(LocalDateTime.now());
        ledger.setCreateTime(LocalDateTime.now());
        puLedgerMapper.insert(ledger);
    }

    private void loginByUsername(String username) {
        StpUtil.login(sysUserService.findByUsername(username).getId());
    }

    private void loginStudent(Long studentId) {
        StpUtil.login(stuStudentService.findByIdAny(studentId).getUserId());
    }

    private static String currentAcademicYear() {
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        return today.getMonthValue() >= 9 ? year + "-" + (year + 1) : (year - 1) + "-" + year;
    }

    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }
}
