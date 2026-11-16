package com.kk.stumanager.common.aspect;

import cn.dev33.satoken.stp.StpUtil;
import tools.jackson.databind.ObjectMapper;   // Boot 4：Jackson 3，包名是 tools.jackson.* 不再是 com.fasterxml.*
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import com.kk.stumanager.modules.system.service.SysOperLogService;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 操作日志切面（AOP 第一个实战）
 *
 * 原理一句话：对标注了 @OperationLog 的 Controller 方法"织入环绕通知"——
 * 方法执行前记录开始时间，执行后（无论成功失败）记录：谁、做了什么、参数、IP、耗时、结果。
 *
 * 关键设计：日志落库失败【绝不】影响业务（finally 里 try-catch 吞掉）。
 */
@Slf4j
@Aspect
@Component
public class OperationLogAspect {

    private final SysOperLogService sysOperLogService;   // 日志落库（整改 #14：REQUIRES_NEW 独立事务，与业务事务隔离）
    private final SysUserMapper sysUserMapper;         // 取操作人账号
    private final ObjectMapper objectMapper;           // 参数转 JSON（Spring 已配置的实例）

    public OperationLogAspect(SysOperLogService sysOperLogService,
                              SysUserMapper sysUserMapper,
                              ObjectMapper objectMapper) {
        this.sysOperLogService = sysOperLogService;
        this.sysUserMapper = sysUserMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 环绕通知 + @annotation 绑定：
     * 被织入的方法必须标了 @OperationLog，且该注解实例直接注入到方法参数 operationLog
     */
    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint pjp, OperationLog operationLog) throws Throwable {
        long start = System.currentTimeMillis();   // ① 开始计时
        String errorMsg = null;                    // 成功时保持 null，失败时记原因
        Object result = null;                      // 正常业务结果
        try {
            result = pjp.proceed();                // ② 放行目标方法（真正的业务在这里执行）
            return result;
        } catch (Throwable e) {
            errorMsg = sanitizeError(e);            // ③ 捕获异常：记「脱敏后」的原因，但必须继续抛给上层处理
            throw e;
        } finally {
            // ④ 无论成功失败都要落日志（finally 保证执行）
            try {
                saveLog(pjp, operationLog, errorMsg, start);
            } catch (Exception ex) {
                // ⑤ 日志写失败：只警告，绝不向上抛（不能让日志搞挂业务）
                log.warn("操作日志写入失败: {}", ex.getMessage());
            }
        }
    }

    /** 组装并写入一条操作日志 */
    private void saveLog(ProceedingJoinPoint pjp, OperationLog operationLog, String errorMsg, long start) {
        SysOperLog logRow = new SysOperLog();
        logRow.setUserId(currentUserId());                        // 谁：登录 ID（未登录=null）
        logRow.setUsername(currentUsername(logRow.getUserId(), pjp.getArgs())); // 谁：账号（冗余存储）
        logRow.setModule(operationLog.module());                  // 哪块业务
        logRow.setAction(operationLog.action());                  // 干了啥
        logRow.setMethod(pjp.getTarget().getClass().getSimpleName() + "." 
                + pjp.getSignature().getName());                  // 哪个方法
        logRow.setParams(toParamsJson(pjp.getArgs()));            // 参数摘要
        logRow.setIp(currentIp());                                // 来自哪
        logRow.setResult(errorMsg == null ? 1 : 0);               // 1成功 0失败
        logRow.setErrorMsg(truncate(errorMsg, 500));              // 失败原因（截断）
        logRow.setCostTime(System.currentTimeMillis() - start);   // 耗时
        logRow.setCreateTime(LocalDateTime.now());
        // 整改 #14：经 Service 落库（REQUIRES_NEW 独立事务）——业务回滚不影响日志，日志失败也不连累业务
        sysOperLogService.saveLog(logRow);
    }

    /** 当前登录用户 ID；未登录（如登录动作本身）返回 null */
    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    /** 操作人账号：先按 userId 查；查不到（未登录）就在参数里反射找 getUsername（登录接口的小技巧） */
    private String currentUsername(Long userId, Object[] args) {
        if (userId != null) {
            var user = sysUserMapper.findByIdAny(userId);   // findByIdAny：不限软删状态
            if (user != null) return user.getUsername();
        }
        for (Object arg : args) {
            try {
                var method = arg.getClass().getMethod("getUsername");
                Object value = method.invoke(arg);
                if (value != null) return value.toString();
            } catch (Exception ignored) {
                // 参数里没有 getUsername（大多数业务参数都没有），跳过即可
            }
        }
        return null;
    }

    /** 参数转 JSON：跳过 Servlet 请求/响应/文件（无法序列化），其余用 Jackson 序列化并截断 */
    String toParamsJson(Object[] args) {
        List<Object> list = Arrays.stream(args)
                .filter(arg -> arg != null
                        && !(arg instanceof ServletRequest)
                        && !(arg instanceof ServletResponse)
                        && !(arg instanceof MultipartFile))
                .collect(Collectors.toList());
        try {
            // 先转结构再按字段递归脱敏：转义引号、嵌套对象和数组都不能绕过。
            Object values = objectMapper.convertValue(list, Object.class);
            return truncate(objectMapper.writeValueAsString(maskSensitive(values)), 2000);
        } catch (Exception e) {
            // 序列化异常可能包含原始值，禁止将异常 message 写入日志。
            return "[参数序列化失败，内容已省略]";
        }
    }

    private Object maskSensitive(Object value) {
        if (value instanceof Map<?, ?> fields) {
            Map<String, Object> masked = new LinkedHashMap<>();
            fields.forEach((key, item) -> {
                String name = String.valueOf(key);
                masked.put(name, isSensitiveField(name) ? "******" : maskSensitive(item));
            });
            return masked;
        }
        if (value instanceof List<?> items) {
            return items.stream().map(this::maskSensitive).toList();
        }
        return value;
    }

    private boolean isSensitiveField(String name) {
        String key = name.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
        return key.contains("password") || key.endsWith("passwd")
                || key.endsWith("apikey") || key.endsWith("secret")
                || key.endsWith("token") || key.endsWith("privatekey")
                || key.equals("authorization") || key.equals("cookie")
                || key.equals("idcard") || key.equals("phone") || key.equals("mobile");
    }

    /** 从请求上下文中拿当前请求，取 IP（必须通过 RequestContextHolder——切面拿不到 Controller 的 request 参数） */
    private String currentIp() {
        try {
            var attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            return IPUtils.getClientIp(attrs.getRequest());
        } catch (Exception e) {
            return null;
        }
    }

    /** 截断工具：参数/错误信息不能把日志表字段撑爆 */
    private String truncate(String text, int maxLen) {
        if (text == null) return null;
        return text.length() > maxLen ? text.substring(0, maxLen) : text;
    }

    /**
     * 错误摘要脱敏（整改 M-32）：业务异常保留面向用户的文案；其余只记异常类名，
     * 避免 SQL 片段 / 约束名 / 脏值落入 sys_oper_log.error_msg 后被 /system/operlog/page 读出。
     */
    private String sanitizeError(Throwable e) {
        if (e instanceof com.kk.stumanager.common.exception.BusinessException) {
            return e.getMessage();
        }
        return e.getClass().getSimpleName();
    }

}