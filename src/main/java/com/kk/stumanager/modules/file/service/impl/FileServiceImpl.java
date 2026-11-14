package com.kk.stumanager.modules.file.service.impl;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.ObjectMetadata;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.file.config.FileStorageProperties;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.file.storage.StoredFile;
import com.kk.stumanager.modules.file.vo.FileUploadVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 文件业务实现（local / oss 双模式）。
 *
 * 设计约束：
 * - 双模式不是两套 Service，而是「一个入口 + 两个私有落盘方法」：校验（白名单/大小/文件名消毒）
 *       只做一次，避免两种模式各写一遍校验、日后只改一处留下漏洞；
 * - 存进磁盘/OSS 的名字一律服务端生成（日期前缀 + UUID + 原扩展名）：
 *       用户上传的原始文件名只用来回显，绝不参与落盘路径——这是防路径穿越最省事的办法；
 * - OSSClient 用 ObjectProvider 延迟取：local 模式下容器里根本没这个 Bean
 *       （见 OssClientConfig 的 @ConditionalOnProperty），构造器直接注入 OSS 会启动即失败。
 */
@Slf4j
@Service
public class FileServiceImpl implements FileService {

    /**
     * 扩展名白名单（小写、不含点）：文档 + 图片 + 压缩包。
     * 用 List 不用 Set：报错文案要把允许的类型原样列给前端，List 顺序稳定；10 个元素查找代价可忽略。
     * 可执行/脚本类（exe/sh/bat/js/svg…）一律拒绝——上传目录只要可预测，就是攻击入口。
     */
    private static final List<String> ALLOWED_EXTENSIONS = List.of(
            "jpg", "jpeg", "png", "gif", "pdf", "doc", "docx", "xls", "xlsx", "zip");

    /** 日期目录格式：uploads/2026/09/xxx.jpg（按月分桶，单目录文件不至于太多） */
    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM");

    /** 存储模式取值：本地磁盘 */
    private static final String MODE_LOCAL = "local";

    /** 存储模式取值：阿里云 OSS */
    private static final String MODE_OSS = "oss";

    /** 回显接口在 context-path 之后的路径段 */
    private static final String VIEW_PATH = "/file/view/";

    /**
     * 存储相对路径白名单（整改 M-15）：只允许字母/数字/点/下划线/斜杠/短横线，
     * 服务端生成的路径（2026/09/uuid.jpg）全部符合。
     * Windows 下 : &lt; &gt; " | * ? 等非法字符会让 Path.of(...) 抛 InvalidPathException → 500，必须在解析前 400 拦掉。
     */
    private static final Pattern SAFE_STORED_PATH = Pattern.compile("^[A-Za-z0-9._/-]+$");

    /** 远程读取单文件硬上限：与上传上限对齐，防止异常地址拖垮识别线程 */
    private static final int MAX_REMOTE_BYTES = 10 * 1024 * 1024;

    private final FileStorageProperties props;
    private final ObjectProvider<OSS> ossProvider;

    /** 远程读取用（oss 模式）；只在后台任务里同步调用，不额外引 WebClient */
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public FileServiceImpl(FileStorageProperties props, ObjectProvider<OSS> ossProvider) {
        this.props = props;
        this.ossProvider = ossProvider;
    }

    @Override
    public FileUploadVO upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        DataSize limit = maxSize();
        if (file.getSize() > limit.toBytes()) {
            throw new BusinessException("文件超过大小限制: " + limit.toMegabytes() + "MB");
        }
        String originalName = sanitizeName(file.getOriginalFilename());   // 先消毒，再取扩展名
        String extension = allowedExtension(originalName);

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            log.error("读取上传流失败: name={}", originalName, e);
            throw new BusinessException(ErrorCode.ERROR, "读取上传文件失败，请重试");
        }

        // 存储键：日期前缀 + UUID + 原扩展名（原始名不进路径，从根上断掉 ../ 穿越）
        String stored = DATE_DIR.format(LocalDate.now()) + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + extension;

        FileUploadVO vo = new FileUploadVO();
        vo.setName(originalName);
        vo.setSize(file.getSize());
        vo.setUrl(MODE_OSS.equals(mode()) ? storeToOss(stored, content) : storeToLocal(stored, content));
        log.info("文件上传成功: mode={} stored={} size={}", mode(), stored, vo.getSize());
        return vo;
    }

    @Override
    public StoredFile load(String stored) {
        if (!MODE_LOCAL.equals(mode())) {
            throw new BusinessException("当前为 OSS 存储，请直接使用上传返回的文件地址");
        }
        String relative = normalizeStored(stored);
        // 白名单正则（整改 M-15）：非法字符（Windows 保留字符、反斜杠、空字节等）先拦成 400，
        // 绝不能让它走到 Path 解析抛 InvalidPathException 冒 500。
        if (!SAFE_STORED_PATH.matcher(relative).matches()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "非法的文件路径");
        }
        if (containsTraversal(relative)) {
            // 提前拒绝明显的 ../ \ 与空字节；但真正的防线是下面的 normalize + startsWith
            throw new BusinessException(ErrorCode.FORBIDDEN, "非法的文件路径");
        }
        Path root = localRoot();
        Path target = root.resolve(relative).normalize();          // 先解析成绝对路径并折叠 ..
        if (!target.startsWith(root)) {
            // 唯一可信防线：解析结果必须仍在 uploads 目录内（/etc/passwd、../application.yml 全在这里被拦掉）
            throw new BusinessException(ErrorCode.FORBIDDEN, "非法的文件路径");
        }
        if (!Files.isRegularFile(target)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        try {
            // 符号链接复核（整改 M-27/L-07）：toRealPath 解析软链后的真实路径必须仍在 root 内，
            // 否则 uploads 里一个指向外部目录的软链就能把任意文件读出去（startsWith 只看字面路径，看不穿软链）
            Path realTarget = target.toRealPath();
            Path realRoot = root.toRealPath();
            if (!realTarget.startsWith(realRoot)) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "非法的文件路径");
            }
            byte[] content = Files.readAllBytes(realTarget);
            return new StoredFile(realTarget.getFileName().toString(),
                    contentTypeOf(realTarget.getFileName().toString()), content);
        } catch (IOException e) {
            log.error("读取本地文件失败: {}", target, e);
            throw new BusinessException(ErrorCode.ERROR, "读取文件失败");
        }
    }

    @Override
    public StoredFile readByUrl(String url) {
        if (!StringUtils.hasText(url)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "文件地址为空");
        }
        String value = url.trim();
        if (MODE_LOCAL.equals(mode())) {
            // local 模式上传返回的是相对地址（/api-dev/file/view/...）；
            // 即使被拼成完整域名，也截取 /file/view/ 之后的部分走本地读取——
            // 不走 HTTP：回显接口要求登录，后台线程没有登录态。
            int index = value.indexOf(VIEW_PATH);
            if (index < 0) {
                throw new BusinessException(ErrorCode.ERROR, "无法解析本地文件地址: " + value);
            }
            return load(value.substring(index + VIEW_PATH.length()));
        }
        return readRemote(value);
    }

    /**
     * OSS 模式：按公网地址下载文件（后台识别任务用）。
     *
     * @param url 完整 http(s) 地址
     * @return 文件内容（MIME 优先取响应头，缺省按扩展名推断）
     */
    private StoredFile readRemote(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new BusinessException(ErrorCode.ERROR, "无法解析 OSS 文件地址: " + url);
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();
            HttpResponse<byte[]> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                throw new BusinessException(ErrorCode.ERROR,
                        "读取文件失败（HTTP " + response.statusCode() + "）");
            }
            byte[] content = response.body();
            if (content == null || content.length == 0) {
                throw new BusinessException(ErrorCode.ERROR, "读取文件失败: 内容为空");
            }
            if (content.length > MAX_REMOTE_BYTES) {
                throw new BusinessException(ErrorCode.ERROR, "文件超过大小限制");
            }
            String fileName = url.substring(url.lastIndexOf('/') + 1);
            if (fileName.contains("?")) {
                fileName = fileName.substring(0, fileName.indexOf('?'));
            }
            String contentType = response.headers().firstValue("Content-Type").orElse(null);
            if (!StringUtils.hasText(contentType)) {
                contentType = contentTypeOf(fileName);
            }
            return new StoredFile(fileName, contentType, content);
        } catch (BusinessException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.ERROR, "读取文件被中断");
        } catch (Exception e) {
            log.warn("远程读取文件失败: url={}", url, e);
            throw new BusinessException(ErrorCode.ERROR, "读取文件失败，请检查存储网络");
        }
    }

    // ==================== local 模式 ====================

    /**
     * 落盘到本地目录。
     *
     * @param stored  服务端生成的相对路径（2026/09/uuid.jpg）
     * @param content 文件字节
     * @return 回显地址（context-path + /file/view/ + stored）
     */
    private String storeToLocal(String stored, byte[] content) {
        Path root = localRoot();
        Path target = root.resolve(stored).normalize();
        try {
            Files.createDirectories(target.getParent());
            // 临时文件 + 原子移动：避免写入中途失败留下半个文件
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.write(tmp, content);
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            log.error("本地文件写入失败: {}", target, e);
            throw new BusinessException(ErrorCode.ERROR, "文件保存失败");
        }
        return contextPath() + VIEW_PATH + stored;
    }

    /**
     * 解析存储根目录（uploads 的绝对路径，配置里写 ./uploads 也能正确定位）。
     *
     * @return 已 normalize 的根目录绝对路径
     */
    private Path localRoot() {
        return Paths.get(props.getLocalDir()).toAbsolutePath().normalize();
    }

    // ==================== oss 模式 ====================

    /**
     * 上传到阿里云 OSS。
     *
     * @param stored  object key（2026/09/uuid.jpg，与本地模式同构，切换模式后历史路径规则不变）
     * @param content 文件字节
     * @return 公网访问地址（自定义域名/CDN 前缀优先，否则 bucket.endpoint 拼默认域名）
     */
    private String storeToOss(String stored, byte[] content) {
        OSS ossClient = ossProvider.getIfAvailable();
        if (ossClient == null) {
            // 理论上到不了：storage=oss 时 OssClientConfig 必然装配了客户端。走到这里说明 Bean 被条件注解挡了
            throw new BusinessException(ErrorCode.ERROR, "OSS 客户端未初始化，请检查 file.storage 与 file.oss 配置");
        }
        String bucket = props.getOss().getBucket();
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(content.length);                       // 不指定长度 SDK 会走 chunked，OSS 不支持
        metadata.setContentType(contentTypeOf(stored));
        try (InputStream in = new ByteArrayInputStream(content)) {
            ossClient.putObject(bucket, stored, in, metadata);
        } catch (OSSException e) {
            // OSSException=请求到了 OSS 被拒（权限/桶名/签名），ClientException=本地网络/配置问题，分开定位更快
            log.error("OSS 拒绝上传: bucket={} key={} code={} message={}", bucket, stored, e.getErrorCode(), e.getErrorMessage());
            throw new BusinessException(ErrorCode.ERROR, "文件上传失败: " + e.getErrorMessage());
        } catch (ClientException e) {
            log.error("OSS 客户端异常: bucket={} key={}", bucket, stored, e);
            throw new BusinessException(ErrorCode.ERROR, "文件上传失败: 无法连接对象存储");
        } catch (IOException e) {
            log.error("读取待上传内容失败: key={}", stored, e);
            throw new BusinessException(ErrorCode.ERROR, "文件上传失败");
        }
        return ossUrl(stored);
    }

    /**
     * 拼 OSS 访问地址。
     *
     * @param stored object key
     * @return 带域名的完整地址（url-prefix 配了就用它，便于挂自定义域名/CDN）
     */
    private String ossUrl(String stored) {
        String prefix = props.getOss().getUrlPrefix();
        if (StringUtils.hasText(prefix)) {
            return trimTrailingSlash(prefix) + "/" + stored;
        }
        // 默认 bucket 域名：https://{bucket}.{endpoint}/{key}
        String host = trimTrailingSlash(stripScheme(props.getOss().getEndpoint()));
        return "https://" + props.getOss().getBucket() + "." + host + "/" + stored;
    }

    // ==================== 校验与工具 ====================

    /**
     * 文件名消毒。
     *
     * 浏览器可能传 "C:\\fakepath\\a.jpg"，攻击者可能传 "../../application.yml"，
     * 这里只保留最后一段、砍掉控制字符与路径分隔符、去掉前导点（防 .gitignore/.env 这类隐藏名）并限长。
     *
     * @param raw 前端传来的原始文件名（可空）
     * @return 只用于展示与取扩展名的安全文件名
     */
    private String sanitizeName(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "file";
        }
        String name = raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);            // 只留最后一段，砍掉任何目录部分
        name = name.replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", ""); // 去掉控制字符与 Windows 非法字符
        name = name.replaceAll("^\\.+", "");                          // 去掉前导点：.. / .env 都不留
        if (!StringUtils.hasText(name)) {
            return "file";
        }
        return name.length() > 100 ? name.substring(name.length() - 100) : name;  // 限长，保留末尾扩展名
    }

    /**
     * 取扩展名并做白名单校验。
     *
     * @param name 已消毒的文件名
     * @return 小写扩展名（不含点）
     */
    private String allowedExtension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            throw new BusinessException("文件缺少扩展名，无法判断类型");
        }
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException("不支持的文件类型: " + extension
                    + "，仅允许 " + String.join("/", ALLOWED_EXTENSIONS));
        }
        return extension;
    }

    /**
     * 按扩展名推断 MIME 类型（交给 Spring 的 MediaTypeFactory，猜不到就按二进制下载处理）。
     *
     * @param fileName 文件名或 object key
     * @return MIME 字符串，如 image/png
     */
    private String contentTypeOf(String fileName) {
        return MediaTypeFactory.getMediaType(fileName)
                .map(MediaType::toString)
                .orElse(MediaType.APPLICATION_OCTET_STREAM_VALUE);
    }

    /**
     * 归一化前端传来的 stored（{*stored} 通配路径变量会带一个前导斜杠）。
     *
     * @param stored 路径变量原始值
     * @return 去掉前导斜杠后的相对路径
     */
    private String normalizeStored(String stored) {
        if (!StringUtils.hasText(stored)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        String value = stored.trim();
        while (value.startsWith("/")) {
            value = value.substring(1);
        }
        return value;
    }

    /**
     * 粗筛可疑路径（真正防线在 load 里的 normalize + startsWith）。
     *
     * 整改 M-15：不再调用 Path.of(relative).isAbsolute()——Windows 下遇到 : &lt; &gt; " | * ? 会抛
     * InvalidPathException 冒 500；非法字符已由 load 的白名单正则提前 400 拦掉。
     *
     * @param relative 相对路径
     * @return true 表示直接拒绝
     */
    private boolean containsTraversal(String relative) {
        return relative.contains("..") || relative.contains("\\") || relative.indexOf('\0') >= 0
                || relative.startsWith("/");
    }

    /**
     * 当前存储模式（统一小写，配了别的值直接报错，别静默按 local 跑）。
     *
     * @return local 或 oss
     */
    private String mode() {
        String value = props.getStorage() == null ? MODE_LOCAL : props.getStorage().trim().toLowerCase(Locale.ROOT);
        if (!MODE_LOCAL.equals(value) && !MODE_OSS.equals(value)) {
            throw new BusinessException(ErrorCode.ERROR, "file.storage 只支持 local 或 oss，当前配置: " + value);
        }
        return value;
    }

    /**
     * 单文件大小上限（file.max-size；没配或写空就兜底 10MB，不给空指针留机会）。
     *
     * @return 大小上限
     */
    private DataSize maxSize() {
        return props.getMaxSize() == null ? DataSize.ofMegabytes(10) : props.getMaxSize();
    }

    /**
     * 取当前请求的 context-path（dev=/api-dev，prod=/api），避免把前缀写死在代码里。
     *
     * @return 形如 /api-dev 的前缀（拿不到请求上下文时返回空串）
     */
    private String contextPath() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String path = attributes.getRequest().getContextPath();
            return path == null ? "" : path;
        }
        return "";
    }

    /**
     * 去掉 URL 末尾斜杠，防止拼出 //。
     *
     * @param url 原始地址
     * @return 去尾斜杠后的地址
     */
    private String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /**
     * 去掉 endpoint 上的协议前缀（配置里写 https://oss-cn-hangzhou.aliyuncs.com 也能拼对域名）。
     *
     * @param endpoint 配置的地域节点
     * @return 纯 host
     */
    private String stripScheme(String endpoint) {
        int index = endpoint.indexOf("://");
        return index >= 0 ? endpoint.substring(index + 3) : endpoint;
    }
}
