package com.kk.stumanager.common.security;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoForRedisTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;

/**
 * 按 app.redis.enabled 注册 Sa-Token 的 Redis DAO。
 *
 * 官方自动配置已由 application.yml 的 spring.autoconfigure.exclude 排除：
 * 这样开关关闭时不会残留 Redis 实现，Sa-Token 会使用其内置的单机内存 DAO（仅测试/本地调试）。
 */
@Configuration
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedisSaTokenConfig {

    @Bean
    public SaTokenDao saTokenDao(RedisConnectionFactory connectionFactory) {
        SaTokenDaoForRedisTemplate dao = new SaTokenDaoForRedisTemplate();
        dao.init(connectionFactory);
        return dao;
    }
}
