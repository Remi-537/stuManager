package com.kk.stumanager.common.utils;

import jakarta.servlet.http.HttpServletRequest;

public class IpUtil {

    /**
     * 获取客户端真实 IP
     */

    public static String getClientIp(HttpServletRequest request) {

        String ip = request.getHeader("x-forwarded-for");
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {}

    }
}
