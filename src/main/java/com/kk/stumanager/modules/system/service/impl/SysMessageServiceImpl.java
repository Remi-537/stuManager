package com.kk.stumanager.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.entity.SysMessage;
import com.kk.stumanager.modules.system.mapper.SysMessageMapper;
import com.kk.stumanager.modules.system.service.SysMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 站内消息业务实现（第 12 课：通用通知能力）。
 *
 * 本课新知识点：
 * ① 消息归属校验：markRead 前先查出来比对 userId——不能只信前端传的 id（越权防护，同踩坑 #22）；
 * ② 分页兜底与动态条件：read 参数三态（null 全部 / 0 未读 / 1 已读）交给 XML <if> 拼接；
 * ③ sendMessage 不标 @Transactional：它被调用方（审批事务）包裹，随业务事务一起提交或回滚。
 */
@Slf4j
@Service
public class SysMessageServiceImpl implements SysMessageService {

    private final SysMessageMapper sysMessageMapper;

    public SysMessageServiceImpl(SysMessageMapper sysMessageMapper) {
        this.sysMessageMapper = sysMessageMapper;
    }

    @Override
    public void sendMessage(Long userId, String title, String content) {
        SysMessage message = new SysMessage();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setIsRead(0);
        message.setCreateTime(LocalDateTime.now());
        sysMessageMapper.insert(message);
    }

    @Override
    public PageResult<SysMessage> myPage(int pageNum, int pageSize, Integer read) {
        // 身份从登录态推导：只查自己的消息
        Long userId = StpUtil.getLoginIdAsLong();
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;

        long total = sysMessageMapper.countByUserId(userId, read);
        List<SysMessage> records = sysMessageMapper.findPageByUserId(userId, read, offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public long unreadCount() {
        return sysMessageMapper.countUnreadByUserId(StpUtil.getLoginIdAsLong());
    }

    @Override
    public void markRead(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysMessage message = sysMessageMapper.findById(id);
        if (message == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "消息不存在: id=" + id);
        }
        // 归属校验：只能标自己的消息（越权防护）。
        // 整改 M-20：他人消息与"消息不存在"逐字同口径返回 404——403 等于告诉调用方
        // "这条消息存在但不属于你"，给出存在性探测信号；越权对调用方而言就是"不存在"。
        if (!userId.equals(message.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "消息不存在: id=" + id);
        }
        sysMessageMapper.markReadById(id);
    }

    @Override
    public void markAllRead() {
        sysMessageMapper.markAllReadByUserId(StpUtil.getLoginIdAsLong());
    }
}
