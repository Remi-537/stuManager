package com.kk.stumanager.common.exception;

import com.kk.stumanager.common.result.ErrorCode;
import lombok.Getter;

/**
 * 业务异常：Service 层遇到「业务规则不允许」的情况（账号重复、用户不存在、状态不允许操作等）时抛出，
 * 由全局异常处理器（GlobalExceptionHandler）统一转换成 Result 返回给前端。
 *
 * <p>本课知识点（Java 异常体系）：
 * <ul>
 *   <li>Throwable 下分两支：Error（系统级，程序不处理）与 Exception；
 *       Exception 又分 RuntimeException（运行时异常，编译期不强制处理）与受检异常（编译期强制 try-catch 或 throws）；</li>
 *   <li>为什么继承 RuntimeException：业务异常随处可能发生，若选受检异常，
 *       每个调用链都要写 throws/捕获，代码全是样板——业界惯例：业务异常一律 RuntimeException；</li>
 *   <li>为什么不用「返回 null 或错误码」代替抛异常：抛异常能立刻中断调用栈（事务也会随之回滚），
 *       并由全局处理器统一兜底，不会漏处理。</li>
 * </ul>
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 错误码（决定返回给前端的 code 与默认文案） */
    private final ErrorCode errorCode;

    /**
     * 只给错误码：文案用错误码自带的默认文案
     *
     * @param errorCode 错误码枚举
     */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMsg());
        this.errorCode = errorCode;
    }

    /**
     * 只给文案：错误码按 BAD_REQUEST(400) 处理
     *
     * @param message 自定义提示
     */
    public BusinessException(String message) {
        super(message);
        this.errorCode = ErrorCode.BAD_REQUEST;
    }

    /**
     * 错误码 + 自定义文案（最常用）
     *
     * @param errorCode 错误码枚举
     * @param message   自定义提示
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
