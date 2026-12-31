package com.kk.stumanager.modules.ai.security;

import com.kk.stumanager.common.exception.BusinessException;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/** Structural field boundary and public-search capability policy; never redacts free text. */
@Component
public class AiPayloadPolicy {
    private static final Pattern PERSONAL_SEARCH =
            Pattern.compile(
                    "(?i).*(?:学号|手机号|电话号码|联系电话|银行卡|身份证|家庭住址|家庭地址|寝室号|宿舍号|学生档案|个人信息|人肉|联系方式|住址|(?:同学|学生|老师).*(?:电话|住址|家庭)).*");
    private static final Pattern PUBLIC_CONTEXT =
            Pattern.compile(
                    ".*(?:政策|制度|规定|办法|条例|流程|申请条件|评选条件|通知|指南|新闻|天气|时间|定义|原理|教程|学习|知识|历史|科学|技术|文化|教育|招生|考试|奖学金|助学金|资助|高校|大学|教育部|怎么做|如何|是什么|介绍|推荐|做法|配方|旅游|景点|电影|音乐|体育|健康|编程|软件|职业|就业|征兵|考试|翻译|总结).*",
                    Pattern.DOTALL);

    private static final Set<String> FORBIDDEN =
            Set.of(
                    "phone",
                    "mobile",
                    "telephone",
                    "bankcard",
                    "bankcardno",
                    "bankaccount",
                    "idcard",
                    "homephone",
                    "householdaddress",
                    "contactaddress",
                    "address",
                    "attachmentjson",
                    "attachments",
                    "emergencyphone",
                    "email",
                    "studentid",
                    "userid",
                    "classid",
                    "collegeid",
                    "recordid",
                    "applicationid",
                    "bedid",
                    "roomid",
                    "decisionid",
                    "caseid",
                    "itemid");

    /** Reject forbidden structured fields, preserving every allowed string byte-for-byte. */
    public Object validatePayload(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach(
                    (key, item) -> {
                        String name = String.valueOf(key);
                        if (FORBIDDEN.contains(name.toLowerCase(Locale.ROOT)))
                            throw new BusinessException("查询结果包含禁止提供的字段");
                        result.put(name, validatePayload(item));
                    });
            return result;
        }
        if (value instanceof Collection<?> list)
            return list.stream().map(this::validatePayload).toList();
        return value;
    }

    /**
     * Search remains a public-information tool, not a substitute for student-data authorization.
     */
    public String publicSearchQuery(String query) {
        if (query == null || query.isBlank() || query.length() > 180)
            throw new BusinessException("联网搜索关键词无效");
        String normalized = query.replaceAll("\\s+", " ").trim();
        if (PERSONAL_SEARCH.matcher(normalized).matches())
            throw new BusinessException("联网搜索只支持公开主题，请勿包含个人身份或联系方式");
        if (!PUBLIC_CONTEXT.matcher(normalized).matches())
            throw new BusinessException("这次搜索未识别到明确的公开主题，请说明要查找的资讯或资料");
        return normalized;
    }
}
