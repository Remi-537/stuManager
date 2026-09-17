package com.kk.stumanager.modules.system.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.entity.SysMessage;
import com.kk.stumanager.modules.system.mapper.SysMessageMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 站内消息服务测试（第 12 课：通用通知能力）。
 *
 * 消息模块的数据权限铁律——消息属于接收人本人，本类逐条验证：
 * ① 身份从登录态推导：myPage/unreadCount 不接 userId 参数，只认 StpUtil 里的登录人；
 *    未登录直接抛 NotLoginException，前端伪造不了"查谁的消息"；
 * ② 归属校验：markRead 先查出消息比对 userId——不能只信前端传的 id（越权防护，同踩坑 #22）：
 *    标他人消息 404（与"消息不存在"同口径，整改 M-20）且消息保持未读（拒绝并不生效）；
 * ③ read 三态过滤：null=全部 / 0=未读 / 1=已读，交给 XML &lt;if&gt; 动态拼接；
 * ④ 全部已读只清自己的未读，他人消息不受影响；
 * ⑤ 分页兜底与上限：非法页码按 1、pageSize 收敛到 1~100；列表按 id 倒序（最新在前）。
 *
 * 计数断言全部用「新注册账号」做收件人：新账号邮箱必然为空，
 * 未读数/分页总数可以精确断言，不受库里历史残留消息干扰。
 */
@SpringBootTest
@Transactional
@DisplayName("站内消息服务测试")
class SysMessageServiceTest {

    @Autowired private SysMessageService sysMessageService;
    @Autowired private SysMessageMapper sysMessageMapper;   // 直查 is_read：断言越权标记"无效果"
    @Autowired private SysUserService sysUserService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock 手动初始化上下文（样板来自 PartyServiceTest）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    /** 最小可用的响应 mock（Cookie 写入等操作全部空实现，够 Sa-Token 内部调用即可） */
    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ===== 工具方法 =====

    /** 断言业务异常且错误码相符（只断言 ErrorCode，不断言中文文案——文案易变，样板来自 OrgUnitServiceTest） */
    private void assertBiz(Executable action, ErrorCode code) {
        BusinessException ex = assertThrows(BusinessException.class, action);
        assertThat(ex.getErrorCode()).isEqualTo(code);
    }

    /** 注册一个全新账号并返回 userId：新账号零消息，计数类断言可精确到个位 */
    private Long freshUser() {
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("um" + System.currentTimeMillis() + SEQ.incrementAndGet());
        reg.setPassword("123456");
        reg.setRealName("消息测试用户");
        return sysUserService.register(reg);
    }

    /** 唯一标题：跨用户隔离断言用（同库多消息也能精确认领"这一条"） */
    private String uniqueTitle(String prefix) {
        return prefix + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    // ===== 一、发送与查询（happy path） =====

    @Test
    @DisplayName("发送-落库未读：我的分页查回、未读数 +1、最新在前")
    void send_shouldPersistUnreadAndShowInMyPage() {
        Long uid = freshUser();
        // sendMessage 是模块内部能力（审批通过通知学生等场景调用），不校验发送者身份
        String title = uniqueTitle("录取通知");
        sysMessageService.sendMessage(uid, title, "恭喜你被录取");

        StpUtil.login(uid);
        PageResult<SysMessage> page = sysMessageService.myPage(1, 10, null);
        assertThat(page.getTotal()).isEqualTo(1);
        SysMessage msg = page.getRecords().get(0);
        assertThat(msg.getTitle()).isEqualTo(title);
        assertThat(msg.getContent()).isEqualTo("恭喜你被录取");
        assertThat(msg.getIsRead()).isZero();          // 新消息恒未读
        assertThat(msg.getCreateTime()).isNotNull();
        assertThat(sysMessageService.unreadCount()).isEqualTo(1);   // 未读计数正确

        // 最新在前（ORDER BY id DESC）：再发一条，第一条排最前
        String title2 = uniqueTitle("报到提醒");
        sysMessageService.sendMessage(uid, title2, "请按时报到");
        assertThat(sysMessageService.myPage(1, 10, null).getRecords().get(0).getTitle())
                .isEqualTo(title2);
        assertThat(sysMessageService.unreadCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("标记已读-自己的消息：isRead=1、未读数 -1、已读列表可查")
    void markRead_ownMessage_shouldWork() {
        Long uid = freshUser();
        sysMessageService.sendMessage(uid, uniqueTitle("通知A"), "内容A");
        sysMessageService.sendMessage(uid, uniqueTitle("通知B"), "内容B");

        StpUtil.login(uid);
        assertThat(sysMessageService.unreadCount()).isEqualTo(2);

        // 标最新一条（列表 id 倒序，第一条即最新）
        Long msgId = sysMessageService.myPage(1, 10, 0).getRecords().get(0).getId();
        sysMessageService.markRead(msgId);

        assertThat(sysMessageService.unreadCount()).isEqualTo(1);   // 未读数正确回落
        assertThat(sysMessageMapper.findById(msgId).getIsRead()).isEqualTo(1);
        // read 三态：这条进了"已读"列表，"未读"列表里不再有它
        assertThat(sysMessageService.myPage(1, 10, 1).getRecords())
                .extracting(SysMessage::getId).contains(msgId);
        assertThat(sysMessageService.myPage(1, 10, 0).getRecords())
                .extracting(SysMessage::getId).doesNotContain(msgId);
    }

    // ===== 二、越权防护（归属校验） =====

    @Test
    @DisplayName("标记已读-消息不存在 404")
    void markRead_missing_shouldThrow404() {
        assertBiz(() -> sysMessageService.markRead(999999L), ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("标记已读-他人消息 404 且保持未读（归属校验，绝不信任前端传的 id；整改 M-20 与不存在同口径）")
    void markRead_othersMessage_shouldThrow404AndStayUnread() {
        Long alice = freshUser();
        Long bob = freshUser();
        sysMessageService.sendMessage(alice, uniqueTitle("Alice的成绩单"), "仅 Alice 可见");

        // 取 Alice 消息的 id（以 Alice 身份查）
        StpUtil.login(alice);
        Long aliceMsgId = sysMessageService.myPage(1, 10, null).getRecords().get(0).getId();

        // Bob 拿着 id 越权标记 → 404（与"消息不存在"同口径，不给存在性探测信号）；且"拒绝"必须无副作用：消息仍未读
        StpUtil.login(bob);
        assertBiz(() -> sysMessageService.markRead(aliceMsgId), ErrorCode.NOT_FOUND);
        assertThat(sysMessageMapper.findById(aliceMsgId).getIsRead()).isZero();
    }

    @Test
    @DisplayName("全部已读-只清自己的未读，他人消息不受影响")
    void markAllRead_shouldOnlyAffectSelf() {
        Long alice = freshUser();
        Long bob = freshUser();
        sysMessageService.sendMessage(alice, uniqueTitle("A1"), "内容");
        sysMessageService.sendMessage(alice, uniqueTitle("A2"), "内容");
        sysMessageService.sendMessage(bob, uniqueTitle("B1"), "内容");

        StpUtil.login(alice);
        sysMessageService.markAllRead();
        assertThat(sysMessageService.unreadCount()).isZero();          // 自己的全清
        assertThat(sysMessageService.myPage(1, 10, 1).getTotal()).isEqualTo(2);

        StpUtil.login(bob);
        assertThat(sysMessageService.unreadCount()).isEqualTo(1);      // 他人的纹丝不动
    }

    // ===== 三、查询口径（三态过滤 + 数据范围 + 登录态） =====

    @Test
    @DisplayName("分页-read 三态过滤：null 全部 / 0 未读 / 1 已读，且只见自己的消息")
    void myPage_readTriStateAndIsolation() {
        Long uid = freshUser();
        Long other = freshUser();
        sysMessageService.sendMessage(uid, uniqueTitle("M1"), "内容");
        sysMessageService.sendMessage(uid, uniqueTitle("M2"), "内容");
        sysMessageService.sendMessage(uid, uniqueTitle("M3"), "内容");
        String otherTitle = uniqueTitle("别人的消息");
        sysMessageService.sendMessage(other, otherTitle, "不该被看见");

        StpUtil.login(uid);
        sysMessageService.markRead(sysMessageService.myPage(1, 10, 0)
                .getRecords().get(0).getId());   // 标掉最新一条 → 2 未读 1 已读

        // 三态：null=全部 3 / 0=未读 2 / 1=已读 1
        assertThat(sysMessageService.myPage(1, 10, null).getTotal()).isEqualTo(3);
        assertThat(sysMessageService.myPage(1, 10, 0).getTotal()).isEqualTo(2);
        assertThat(sysMessageService.myPage(1, 10, 1).getTotal()).isEqualTo(1);

        // 数据范围：查询按登录态的 userId 圈定，他人消息绝不出现在我的列表
        List<SysMessage> mine = sysMessageService.myPage(1, 100, null).getRecords();
        assertThat(mine).extracting(SysMessage::getTitle).doesNotContain(otherTitle);
        assertThat(mine).allMatch(m -> m.getUserId().equals(uid));
    }

    @Test
    @DisplayName("分页-参数兜底与上限：非法页码按 1、pageSize 收敛 1~100")
    void myPage_pagingDefaultsAndCap() {
        Long uid = freshUser();
        for (int i = 1; i <= 105; i++) {
            sysMessageService.sendMessage(uid, "批量消息" + i, "内容");
        }

        StpUtil.login(uid);
        // 兜底：pageNum=0、pageSize=0 → 按 1/10 处理（total 仍是全量 105）
        PageResult<SysMessage> p1 = sysMessageService.myPage(0, 0, null);
        assertThat(p1.getTotal()).isEqualTo(105);
        assertThat(p1.getRecords()).hasSize(10);

        // 上限：pageSize=500 被收敛到 100（防一次拉全表），total 不受影响
        PageResult<SysMessage> p2 = sysMessageService.myPage(1, 500, null);
        assertThat(p2.getRecords()).hasSize(100);
        assertThat(p2.getTotal()).isEqualTo(105);

        // 第 2 页从第 101 条开始：offset 计算正确（(2-1)*100）
        assertThat(sysMessageService.myPage(2, 100, null).getRecords()).hasSize(5);
    }

    @Test
    @DisplayName("未登录-查询直接抛 NotLoginException（身份只能来自登录态）")
    void myPage_withoutLogin_shouldThrowNotLoginException() {
        // 退出登录后调查询：Service 不接 userId 参数，身份只能从 StpUtil 推导——
        // 没有登录态就抛 NotLoginException，由全局异常处理器转 401，前端无法"替别人查"
        StpUtil.logout();
        assertThrows(NotLoginException.class, () -> sysMessageService.myPage(1, 10, null));
        assertThrows(NotLoginException.class, () -> sysMessageService.unreadCount());
    }
}
