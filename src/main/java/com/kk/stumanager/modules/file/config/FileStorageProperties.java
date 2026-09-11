package com.kk.stumanager.modules.file.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/**
 * 文件存储配置（对应 application.yml 的 file 配置节）。
 *
 * 第 44 课知识点（类型安全的配置绑定 @ConfigurationProperties）：
 * - prefix="file"：把 file.* 那一坨 YAML 一次性绑到本类字段，比到处写 @Value 更好维护；
 * - 字段名与配置名靠「松散绑定」对应：local-dir ↔ localDir、access-key-id ↔ accessKeyId；
 * - ${ENV:默认值} 写在 YAML 里，本类只声明类型——环境变量、Jasypt ENC() 都在 Environment 层就解析完了；
 * - 必须加 @Component（或用 @EnableConfigurationProperties 显式启用），否则 Spring 扫描不到，
 *       注解读了也白读（这是 @ConfigurationProperties 最常见的"配置不生效"坑）。
 *
 * 开发只改 file.storage 就能在「本地磁盘 / 阿里云 OSS」之间切换，业务代码零改动。
 */
@Data
@Component
@ConfigurationProperties(prefix = "file")
public class FileStorageProperties {

    /** 存储模式：local=本地磁盘（开发默认），oss=阿里云 OSS（生产）。其他值直接报错 */
    private String storage = "local";

    /** 本地存储根目录（相对路径按启动进程的工作目录解析，默认 ./uploads） */
    private String localDir = "./uploads";

    /** 单文件大小上限（支持 10MB / 512KB 这种带单位写法；还要不超 spring.servlet.multipart 的上限） */
    private DataSize maxSize = DataSize.ofMegabytes(10);

    /** 阿里云 OSS 配置（storage=oss 时必填 endpoint/bucket/accessKey 四项） */
    private final Oss oss = new Oss();

    /**
     * 阿里云 OSS 单项配置。
     *
     * 刻意与 Spring 的 spring.aws.* 之类命名隔开，用自己的 file.oss 前缀，教学项目不跟依赖注入的自动配置打架。
     */
    @Data
    public static class Oss {

        /** 地域节点，如 oss-cn-hangzhou.aliyuncs.com；同地域 ECS 用内网节点 oss-cn-hangzhou-internal.aliyuncs.com（免流量费） */
        private String endpoint = "";

        /** Bucket 名称（不带域名前缀），如 stu-manager */
        private String bucket = "";

        /** RAM 子账号 AccessKey ID（生产用 Jasypt ENC() 包裹后填这里） */
        private String accessKeyId = "";

        /** RAM 子账号 AccessKey Secret（严禁把明文提交进仓库） */
        private String accessKeySecret = "";

        /** 自定义域名/CDN 前缀，如 https://static.example.com；留空则按 bucket.endpoint 拼默认公网域名 */
        private String urlPrefix = "";
    }
}
