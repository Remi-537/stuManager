package com.kk.stumanager.modules.file.config;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.auth.CredentialsProvider;
import com.aliyun.oss.common.auth.DefaultCredentialProvider;
import com.aliyun.oss.common.comm.Protocol;
import com.aliyun.oss.common.comm.SignVersion;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * 阿里云 OSS 客户端装配。
 *
 * 第 44 课知识点（按需装配 Bean @ConditionalOnProperty）：
 * - 只有 file.storage=oss 时才创建 OSSClient。本地开发（storage=local）压根不读 AK/SK，
 *       少了这个条件注解，没配 AK 的开发机一启动就炸——"配置类也要讲条件"；
 * - 单例复用：官方明确 OSSClient 线程安全、内部维护连接池，一个应用一个就够，
 *       千万别每次上传 new 一个（连接风暴 + 内存泄漏）；
 * - destroyMethod="shutdown"：容器关闭时释放连接池，不写就会留下挂死的 HTTP 连接线程。
 *
 * 签名版本：阿里云已宣布新建 Bucket 停止支持 V1 签名（2025-09-01 起），所以这里显式用 V4。
 * V4 必须带地域 ID，而配置里只给了 endpoint（阿里云官方要求的最小配置集），
 * 因此从 endpoint 反推 region：oss-cn-hangzhou[-internal].aliyuncs.com → cn-hangzhou。
 * 反推不出来（自定义域名当 endpoint 这类非标准写法）就退回 V1，并在日志里点名警告。
 */
@Slf4j
@Configuration
public class OssClientConfig {

    /** 内网节点后缀，如 oss-cn-hangzhou-internal.aliyuncs.com（同地域 ECS 走内网，免公网流量费） */
    private static final String INTERNAL_SUFFIX = "-internal";

    /**
     * 创建并托管 OSS 客户端单例。
     *
     * @param props 文件存储配置（file.oss.* 已绑定好）
     * @return OSS 客户端；容器关闭时自动调用 shutdown 释放连接池
     */
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(prefix = "file", name = "storage", havingValue = "oss")
    public OSS ossClient(FileStorageProperties props) {
        FileStorageProperties.Oss oss = props.getOss();
        if (!StringUtils.hasText(oss.getEndpoint()) || !StringUtils.hasText(oss.getBucket())
                || !StringUtils.hasText(oss.getAccessKeyId()) || !StringUtils.hasText(oss.getAccessKeySecret())) {
            // 快速失败：配了 oss 却没配全，启动就报错，比上传时才 500 好排查十倍
            throw new IllegalStateException("file.storage=oss，但 file.oss 的 endpoint/bucket/access-key-id/access-key-secret 未配置齐全"
                    + "（可用环境变量 OSS_ENDPOINT / OSS_BUCKET / OSS_AK_ID / OSS_AK_SECRET 注入）");
        }
        CredentialsProvider credentials = new DefaultCredentialProvider(oss.getAccessKeyId(), oss.getAccessKeySecret());

        ClientBuilderConfiguration clientConfig = new ClientBuilderConfiguration();
        clientConfig.setProtocol(Protocol.HTTPS);          // 生产强制 HTTPS，别用 SDK 默认的明文 HTTP

        String region = resolveRegion(oss.getEndpoint());
        if (region != null) {
            clientConfig.setSignatureVersion(SignVersion.V4);
            log.info("OSS 客户端初始化：endpoint={}, region={}, 签名=V4", oss.getEndpoint(), region);
            return OSSClientBuilder.create()
                    .endpoint(oss.getEndpoint())
                    .credentialsProvider(credentials)
                    .clientConfiguration(clientConfig)
                    .region(region)
                    .build();
        }
        // 非标准 endpoint（如把自定义域名当 endpoint 用）推不出地域，V4 用不了，只能退回 V1
        log.warn("OSS endpoint[{}] 不是 oss-<region>.aliyuncs.com 标准格式，无法推导地域，退回 V1 签名。"
                + "新建 Bucket 可能拒绝 V1，建议 endpoint 填标准域名", oss.getEndpoint());
        return new OSSClientBuilder().build(oss.getEndpoint(), oss.getAccessKeyId(), oss.getAccessKeySecret());
    }

    /**
     * 从 endpoint 反推地域 ID。
     *
     * @param endpoint 配置的 OSS 节点，允许带 http(s):// 前缀与内网后缀
     * @return 地域 ID（如 cn-hangzhou）；非标准域名返回 null（调用方据此退回 V1）
     */
    static String resolveRegion(String endpoint) {
        if (!StringUtils.hasText(endpoint)) {
            return null;
        }
        String host = endpoint.trim().toLowerCase(Locale.ROOT);
        int schemeEnd = host.indexOf("://");
        if (schemeEnd >= 0) {
            host = host.substring(schemeEnd + 3);                     // 去掉 https://
        }
        int firstDot = host.indexOf('.');
        if (firstDot > 0) {
            host = host.substring(0, firstDot);                       // 只留第一段（oss-cn-hangzhou / bucket 前缀等）
        }
        if (!host.startsWith("oss-")) {
            return null;                                              // 自定义域名等非标写法：推不出来
        }
        host = host.substring("oss-".length());
        if (host.endsWith(INTERNAL_SUFFIX)) {
            host = host.substring(0, host.length() - INTERNAL_SUFFIX.length());  // 去掉内网后缀 -internal
        }
        return host.isEmpty() ? null : host;                          // 正常就是 cn-hangzhou / ap-southeast-1 这种
    }
}
