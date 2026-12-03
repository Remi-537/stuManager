package com.kk.stumanager.common.result;

/**
 * 错误码枚举：把系统里散落的数字统一收编，禁止在业务代码里出现"魔法数字"。
 *
 * 当前模块设计约束（枚举 enum）：
 * - 枚举是「有限个常量实例的类」：SUCCESS、BAD_REQUEST……都是 ErrorCode 类型的唯一实例；
 * - 枚举可以有字段和构造器：code 是响应码，msg 是默认提示文案；
 * - 用法示例：ErrorCode.SUCCESS.getCode()、ErrorCode.ERROR.getMsg()。
 *
 * 完整错误码分段规划见 docs/01-架构设计文档.md 第 6.2 节。
 */
public enum ErrorCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限"),
    NOT_FOUND(404, "资源不存在"),
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),
    ERROR(500, "系统异常"),

    /**
     * 登录传输加密：一次性凭证（nonce）缺失/过期/已使用，或密码密文解不开。
     * 取 10xx（系统模块业务码段，见 docs/01 §6.2），刻意不复用 401 ——
     * 401 在前端的语义是「会话失效 → 清登录态跳登录」，而此处用户还没登录，两者不能混。
     */
    LOGIN_CREDENTIAL_INVALID(1001, "登录凭证已失效，请重新提交"),

    /**
     * 首次登录 / 管理员重置密码后，必须先修改密码才能访问其它接口。
     * 前端收到该码后应跳转「修改密码」页，而不是清登录态。
     */
    PASSWORD_CHANGE_REQUIRED(1002, "请先修改初始密码"),

    /** 报文加密：请求未携带加密会话（仅在 enforce=true 时出现） */
    TRANSPORT_CRYPTO_REQUIRED(1003, "后台服务异常，请联系辅导员"),

    /** 报文加密：会话不存在或已过期，前端应重新握手后重试 */
    TRANSPORT_CRYPTO_SESSION_EXPIRED(1004, "后台服务异常，请联系辅导员"),

    /** 报文加密：时间戳/nonce/密文校验失败，前端不应自动重试 */
    TRANSPORT_CRYPTO_INVALID(1005, "后台服务异常，请联系辅导员"),

    /** 报文加密：服务端密钥已轮换，前端应重新握手后重试 */
    TRANSPORT_CRYPTO_KEY_MISMATCH(1006, "后台服务异常，请联系辅导员");

    /** 响应码：200 成功，4xx 客户端错误，5xx 服务端错误 */
    private final int code;

    /** 默认提示文案 */
    private final String msg;

    /**
     * 枚举构造器：只能是 private（Java 语法规定），由枚举常量声明时调用。
     *
     * @param code 响应码
     * @param msg  提示文案
     */
    ErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public int getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}