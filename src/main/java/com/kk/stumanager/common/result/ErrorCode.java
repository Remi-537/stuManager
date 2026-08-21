package com.kk.stumanager.common.result;

/**
 * 错误码枚举：把系统里散落的数字统一收编，禁止在业务代码里出现"魔法数字"。
 *
 * <p>本课知识点（枚举 enum）：
 * <ul>
 *   <li>枚举是「有限个常量实例的类」：SUCCESS、BAD_REQUEST……都是 ErrorCode 类型的唯一实例；</li>
 *   <li>枚举可以有字段和构造器：code 是响应码，msg 是默认提示文案；</li>
 *   <li>用法示例：ErrorCode.SUCCESS.getCode()、ErrorCode.ERROR.getMsg()。</li>
 * </ul>
 *
 * <p>完整错误码分段规划见 docs/01-架构设计文档.md 第 6.2 节。
 */
public enum ErrorCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限"),
    NOT_FOUND(404, "资源不存在"),
    ERROR(500, "系统异常");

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
