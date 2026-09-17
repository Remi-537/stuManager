package com.kk.stumanager.modules.disc.task;

import com.kk.stumanager.modules.disc.entity.DiscDecision;
import com.kk.stumanager.modules.disc.mapper.DiscDecisionMapper;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 处分期满提醒定时任务（第 15 课：@Scheduled 入门）。
 *
 * 【知识点①】@Scheduled 三要素：
 *   ① 启动类要开 @EnableScheduling（全局调度开关）；
 *   ② 本类要被 Spring 管理（@Component）；
 *   ③ 方法上用 @Scheduled 声明执行计划（本课 cron="0 0 8 * * ?" = 每天 08:00:00）。
 *
 * 【知识点②】幂等去重（本课核心）：
 *   任务每天跑一次，如果只按"到期"判断，学生会每天收到重复提醒。
 *   expire_notified 标记列让任务"到期且未提醒"才发消息，发完立刻置 1——
 *   与第 11 课种子脚本的"自愈式"是同一思想：任务无论跑多少次，结果都收敛。
 *
 * 【第 47 课 M-04 修正】原实现"先发送、后标记"：多实例/并发执行时两方都能查到同一行，
 *   各发一条（非幂等）；且 updateExpireNotified 没有 expire_notified=0 前置。
 *   现在改为「先抢占标记成功才发送」：UPDATE ... WHERE expire_notified=0 是 CAS，
 *   返回 0 说明已被本轮或别的实例处理，直接跳过——同一处分只提醒一次。
 *
 * 【知识点③】逐条 try-catch：
 *   批量任务里一条数据失败不该拖垮整批（与第 10 课 EasyExcel 逐行容错同构）。
 */
@Slf4j
@Component
public class DiscExpireReminderJob {

    private final DiscDecisionMapper discDecisionMapper;
    private final StuStudentService stuStudentService;
    private final SysMessageService sysMessageService;

    public DiscExpireReminderJob(DiscDecisionMapper discDecisionMapper,
                                 StuStudentService stuStudentService,
                                 SysMessageService sysMessageService) {
        this.discDecisionMapper = discDecisionMapper;
        this.stuStudentService = stuStudentService;
        this.sysMessageService = sysMessageService;
    }

    /** 每天 08:00：扫描"已生效、已满期限、未提醒"的处分，站内消息提醒学生可申请解除 */
    @Scheduled(cron = "0 0 8 * * ?")
    public void remindExpired() {
        List<DiscDecision> expired = discDecisionMapper.findExpiredEffective(LocalDate.now());
        if (expired.isEmpty()) {
            return;
        }
        for (DiscDecision decision : expired) {
            try {
                // ① 先抢占"已提醒"标记（CAS：expire_notified 0→1）。
                //    返回 0 = 已被本轮或其它实例抢先处理，跳过，不重复发送（幂等的关键）。
                if (discDecisionMapper.updateExpireNotified(decision.getId()) == 0) {
                    continue;
                }
                // ② 抢到标记才发送；学生无档案/无登录账号则本次不发（标记已置，后续不再反复扫描）
                StuStudent student = stuStudentService.findByIdAny(decision.getStudentId());
                if (student == null || student.getUserId() == null) {
                    continue;
                }
                sysMessageService.sendMessage(student.getUserId(), "处分期满提醒",
                        "你的处分（文号：" + decision.getDecisionNo() + "）已满期限，可申请解除处分。");
            } catch (Exception e) {
                log.warn("处分期满提醒失败 decisionId={}: {}", decision.getId(), e.getMessage());
            }
        }
        log.info("处分期满提醒完成，共提醒 {} 条", expired.size());
    }
}
