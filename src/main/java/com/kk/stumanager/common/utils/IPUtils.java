package com.kk.stumanager.common.utils;

import jakarta.servlet.http.HttpServletRequest;

/**
 * IP 地址工具类
 */
public class IPUtils {

    /**
     * 是否信任反向代理下发的 X-Forwarded-For 等请求头（整改 L-06）。
     * 默认 false —— 直连部署下这些头可被客户端任意伪造，只能用于日志、不可作为安全判定依据；
     * 反向代理（Nginx）部署时用 -Dapp.trust-proxy=true 或环境变量 APP_TRUST_PROXY=true 开启。
     */
    private static final boolean TRUST_PROXY = Boolean.parseBoolean(
            System.getProperty("app.trust-proxy", System.getenv().getOrDefault("APP_TRUST_PROXY", "false")));

    /**
     * 获取客户端真实 IP
     */
    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }

        // 不信任代理头时直接用连接对端地址，杜绝伪造 X-Forwarded-For 污染日志/审计
        if (!TRUST_PROXY) {
            return request.getRemoteAddr();
        }

        String ip = request.getHeader("X-Forwarded-For");
        if (isValidIp(ip)) {
            // 多个代理时，取第一个 IP
            int index = ip.indexOf(",");
            if (index != -1) {
                ip = ip.substring(0, index).trim();
            }
            return ip;
        }

        ip = request.getHeader("Proxy-Client-IP");
        if (isValidIp(ip)) return ip;

        ip = request.getHeader("WL-Proxy-Client-IP");
        if (isValidIp(ip)) return ip;

        ip = request.getHeader("HTTP_CLIENT_IP");
        if (isValidIp(ip)) return ip;

        ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        if (isValidIp(ip)) return ip;

        ip = request.getHeader("X-Real-IP");
        if (isValidIp(ip)) return ip;

        return request.getRemoteAddr();
    }

    private static boolean isValidIp(String ip) {
        return ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip);
    }

    /**
     * 判断是否为内网 IP
     */
    public static boolean isInternalIp(String ip) {
        if (ip == null) return true;

        // 127.0.0.1 或 0:0:0:0:0:0:0:1
        if ("127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)) {
            return true;
        }

        // 内网 IP 段
        if (ip.startsWith("192.168.") ||
                ip.startsWith("10.") ||
                ip.startsWith("172.16.") ||
                ip.startsWith("172.17.") ||
                ip.startsWith("172.18.") ||
                ip.startsWith("172.19.") ||
                ip.startsWith("172.20.") ||
                ip.startsWith("172.21.") ||
                ip.startsWith("172.22.") ||
                ip.startsWith("172.23.") ||
                ip.startsWith("172.24.") ||
                ip.startsWith("172.25.") ||
                ip.startsWith("172.26.") ||
                ip.startsWith("172.27.") ||
                ip.startsWith("172.28.") ||
                ip.startsWith("172.29.") ||
                ip.startsWith("172.30.") ||
                ip.startsWith("172.31.") ||
                ip.startsWith("localhost") ||
                ip.startsWith("::1")) {
            return true;
        }

        return false;
    }
}