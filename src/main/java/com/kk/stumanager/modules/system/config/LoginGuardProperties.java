package com.kk.stumanager.modules.system.config;

import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * 登录失败锁定配置（对应 application.yml 的 security.login.guard）。
 *
 * 账号与 IP 分开计数：账号阈值防针对个人的暴力破解，IP 阈值防撞库（同一来源批量试不同账号）。
 */
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "security.login.guard")
public class LoginGuardProperties {

    /** 同一账号在窗口期内允许的最大失败次数 */
    @Min(1)
    private int maxFailures = 5;

    /** 失败计数窗口（秒） */
    @Min(1)
    private int failureWindowSeconds = 900;

    /** 命中阈值后的锁定时长（秒） */
    @Min(1)
    private int lockSeconds = 900;

    /** 同一 IP 在窗口期内允许的最大失败次数（阈值高于账号，避免 NAT 下误伤） */
    @Min(1)
    private int ipMaxFailures = 30;
}
