package com.kk.stumanager;

import cn.dev33.satoken.SaManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@Slf4j
@SpringBootApplication
@EnableScheduling   // 第 15 课：开启定时任务总开关（@Scheduled 注解生效的前提）
public class StuManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(StuManagerApplication.class, args);
        // log.info("启动成功，Sa-Token 配置如下：{}", SaManager.getConfig());
    }

}
