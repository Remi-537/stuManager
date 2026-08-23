package com.kk.stumanager.common.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置（第 9 课：MP 入门）。
 *
 * 关键坑：MP 的 {@code Page<T>} 分页<b>必须注册分页插件</b>才生效——
 * 不注册时 Page 查询不会拼 LIMIT，会退化成"查全表"（数据量小不易察觉，大表直接出事）。
 * 注册顺序：分页插件一般放最后（先执行其它插件如多租户）。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();   // 插件容器
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL)); // 分页插件（指定数据库方言）
        return interceptor;
    }
}
