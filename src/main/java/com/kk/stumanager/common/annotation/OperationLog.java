package com.kk.stumanager.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解：标在 Controller 方法上，由 AOP 切面自动记录（第 8 课）。
 *
 * <p>知识点：</p>
 * <ul>
 *   <li>{@link Target} METHOD：只能标方法；</li>
 *   <li>{@link Retention} RUNTIME：运行时可见——切面才能读到（源码/类级保留都不行）；</li>
 *   <li>注解本身只携带"元数据"（模块名/动作名），真正的行为在切面里。</li>
 * </ul>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {

    /** 模块名：如 用户管理 */
    String module();

    /** 动作名：如 新增用户 */
    String action();
}
