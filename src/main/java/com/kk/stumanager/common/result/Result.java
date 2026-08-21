package com.kk.stumanager.common.result;

import lombok.Data;

/**
 * 统一返回体：所有接口的返回值都包一层 Result，前端只认这一种结构：
 * <pre>{ "code": 200, "msg": "操作成功", "data": {...} }</pre>
 *
 * <p>本课知识点（泛型）：
 * <ul>
 *   <li>class Result&lt;T&gt;：T 是类型参数，使用时由编译器推断，
 *       例如 Result&lt;List&lt;SysUser&gt;&gt; 表示 data 是 List&lt;SysUser&gt;；</li>
 *   <li>静态工厂方法（简单工厂思想）：调用方不用自己 new + 逐个 set，
 *       直接 Result.success(xxx) / Result.error(...)；</li>
 *   <li>泛型静态方法：public static &lt;T&gt; Result&lt;T&gt; success(T data)
 *       —— 方法自己的 &lt;T&gt; 与类的 &lt;T&gt; 是两回事，各管各的；</li>
 *   <li>@Data 生成 getter/setter，Jackson 序列化时靠 getter 输出 code/msg/data 三个字段。</li>
 * </ul>
 *
 * <p>配套的全局异常处理器将在第 3 课加入，届时所有异常也会被统一包装成 Result。
 */
@Data
public class Result<T> {

    /** 响应码，见 {@link ErrorCode} */
    private Integer code;

    /** 提示信息 */
    private String msg;

    /** 业务数据，类型由调用方决定 */
    private T data;

    /**
     * 成功（无数据）
     *
     * @return 统一返回体，data 为 null
     */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 成功（带数据）
     *
     * @param data 业务数据
     * @return 统一返回体，data 为传入数据
     */
    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.setCode(ErrorCode.SUCCESS.getCode());
        result.setMsg(ErrorCode.SUCCESS.getMsg());
        result.setData(data);
        return result;
    }

    /**
     * 失败（自定义响应码与文案）
     *
     * @param code 响应码
     * @param msg  提示文案
     * @return 统一返回体，data 为 null
     */
    public static <T> Result<T> error(int code, String msg) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        return result;
    }

    /**
     * 失败（使用错误码枚举）
     *
     * @param errorCode 错误码枚举
     * @return 统一返回体，data 为 null
     */
    public static <T> Result<T> error(ErrorCode errorCode) {
        return error(errorCode.getCode(), errorCode.getMsg());
    }
}
