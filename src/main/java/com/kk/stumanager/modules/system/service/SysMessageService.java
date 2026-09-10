package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.entity.SysMessage;

/**
 * 站内消息业务接口（通用能力：审批结果、预警提醒等场景发消息）。
 *
 * 数据权限铁律：消息属于接收人本人——
 * myPage/unreadCount 从登录态推导 userId，markRead 前校验消息归属，绝不信任前端传的 id。
 */
public interface SysMessageService {

    /** 发消息（模块内部调用：如请假审批通过时通知学生；与业务同事务） */
    void sendMessage(Long userId, String title, String content);

    /** 我的消息分页（read 可空：null=全部 / 0=未读 / 1=已读） */
    PageResult<SysMessage> myPage(int pageNum, int pageSize, Integer read);

    /** 我的未读数（顶栏铃铛角标用） */
    long unreadCount();

    /** 单条标为已读（只能标自己的） */
    void markRead(Long id);

    /** 全部标为已读 */
    void markAllRead();
}
