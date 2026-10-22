package com.kk.stumanager.modules.activity.service;

import com.kk.stumanager.modules.activity.vo.CheckinCodeVO;
import com.kk.stumanager.modules.activity.vo.CheckinPreviewVO;
import com.kk.stumanager.modules.activity.vo.CheckinResultVO;

/**
 * 活动签到 / 签退（第 60 课）。
 *
 * 鉴权口径：token 只回答"哪个活动、什么用途、是否过期"；**身份一律由 Sa-Token 登录态认定**，
 * 因此二维码外传不能替他人签到。计分口径：签到（或需签退活动的签退）只产生 **PU 待发放**，
 * 需主办组织管理员确认发放后才到账。
 */
public interface ActivityCheckinService {

    /** 生成签到/签退二维码（10 秒有效；生成即作废同活动同用途的旧码） */
    CheckinCodeVO generateCode(Long activityId, Integer purpose);

    /** 扫码预览：活动信息 + 我的报名/签到状态（只读，不改变状态） */
    CheckinPreviewVO preview(String token);

    /** 扫码签到（需签退的活动此处不计分，等签退） */
    CheckinResultVO checkin(String token);

    /** 扫码签退（需签退的活动：签退成功才产生 PU 待发放） */
    CheckinResultVO checkout(String token);

    /**
     * 教师手动补签（留痕：checkin_type=2）。
     *
     * <p>为什么补签不校验时间窗？——补签的语义就是"学生到场了但没扫上码"，
     * 拿时间窗卡住它等于让这个功能永远用不了。代价是它必须**留痕**：方式字段写 2，
     * 与扫码签到（1）区分开，事后审计能看出哪些分是人给的。
     *
     * @param activityId 活动 ID（必须是该报名行所属活动，防张冠李戴）
     * @param signupId   报名记录 ID
     * @param remark     补签备注（可空，便于事后解释"为什么给他补"）
     */
    void manualCheckin(Long activityId, Long signupId, String remark);

    /** 教师补签退（留痕：checkout_type=2）；需签退的活动补签退成功才会产生 PU 待发放 */
    void manualCheckout(Long activityId, Long signupId, String remark);
}
