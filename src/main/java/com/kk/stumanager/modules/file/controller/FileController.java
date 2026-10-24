package com.kk.stumanager.modules.file.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.file.storage.StoredFile;
import com.kk.stumanager.modules.file.vo.FileUploadVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

/** 文件上传 */
@Slf4j
@RestController
@RequestMapping("/file")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    // 权限：需登录（任意角色）——上传会占用存储，至少不能对游客开放。
    /**
     * 上传文件
     *
     * 支持两种存储模式（由 file.storage 决定）：local 落 uploads 目录并返回回显地址；oss 调阿里云 putObject 并返回公网地址。
     *
     * @param file 上传的文件（multipart 表单字段名 file，必填；扩展名限 jpg/jpeg/png/gif/pdf/doc/docx/xls/xlsx/zip，大小限 file.max-size）
     * @return 统一返回体；成功时 code=200 且 data 为 `FileUploadVO`（url 访问地址、name 原始文件名、size 字节数）；类型不合法或超限 code=400
     */
    @SaCheckLogin
    @OperationLog(module = "文件管理", action = "上传文件")
    @PostMapping("/upload")
    public Result<FileUploadVO> upload(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        log.info("用户[{}] 请求[上传文件 name={} size={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                file == null ? null : file.getOriginalFilename(), file == null ? 0 : file.getSize(),
                IPUtils.getClientIp(request));
        return Result.success(fileService.upload(file));
    }

    // 权限：需登录（任意角色）；仅 local 模式生效，OSS 模式直接用上传返回的公网地址。
    /**
     * 查看已上传文件
     *
     * 路径含斜杠（日期目录 2026/09/xxx.jpg），故用 {*stored} 通配变量捕获整段剩余路径。
     * 服务端只接受解析后仍落在 uploads 目录内的路径，越界一律 403。
     * 响应统一加 X-Content-Type-Options: nosniff；默认图片 inline 预览、其余 attachment 下载；
     * `inline=1` 可让 PDF 在浏览器内打开，`download=1` 强制所有类型下载并按 `name` 回填下载文件名。
     *
     * @param stored   上传接口返回地址里 /file/view/ 之后的剩余路径（形如 2026/09/uuid.jpg，必填）
     * @param inline   1=允许 PDF 内联预览（图片本来就内联）；其他值/不传保持附件下载
     * @param download 1=强制下载（图片也不例外），并优先使用 name 作为下载名
     * @param name     下载时展示的原始文件名（已消毒；仅用于 Content-Disposition）
     * @return 文件字节流（Content-Type 按扩展名推断）；路径越界 code=403、文件不存在 code=404
     */
    @SaCheckLogin
    @GetMapping("/view/{*stored}")
    public ResponseEntity<byte[]> view(@PathVariable String stored,
                                       @RequestParam(required = false) Integer inline,
                                       @RequestParam(required = false) Integer download,
                                       @RequestParam(required = false) String name,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[查看文件 stored={}], IP地址为 {}", StpUtil.getLoginIdAsString(), stored, IPUtils.getClientIp(request));
        StoredFile file = fileService.load(stored);
        String contentType = file.getContentType();
        // 整改 M-27：默认只允许图片内联；PDF 需显式 inline=1 才内联（业务侧明确要预览时）；
        // doc/docx/xls/xlsx/zip 等浏览器无法渲染，保持 attachment 强制下载。
        boolean image = contentType != null && contentType.startsWith("image/");
        boolean pdf = MediaType.APPLICATION_PDF_VALUE.equalsIgnoreCase(contentType);
        boolean forceDownload = download != null && download == 1;
        boolean asInline = !forceDownload && (image || (pdf && inline != null && inline == 1));
        // 下载名交给 ContentDisposition 编码：中文按 RFC 5987 输出 filename*，不直接拼进响应头
        String fileName = forceDownload ? safeDownloadName(name, file.getName()) : file.getName();
        ContentDisposition disposition = (asInline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(fileName, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                // nosniff：禁止浏览器按内容猜测 MIME 类型（整改 M-27）
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400")
                .body(file.getContent());
    }

    /** 下载名消毒：只留文件名本身，去掉路径、控制字符与 Windows 非法字符；异常时回退服务端安全名。 */
    private String safeDownloadName(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String value = raw.replace('\\', '/');
        value = value.substring(value.lastIndexOf('/') + 1)
                .replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", "")
                .trim();
        if (value.isEmpty()) {
            return fallback;
        }
        return value.length() > 120 ? value.substring(value.length() - 120) : value;
    }
}
