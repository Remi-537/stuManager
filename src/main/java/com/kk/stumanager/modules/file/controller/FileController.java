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
     * 响应统一加 X-Content-Type-Options: nosniff；图片 inline 预览，其余（pdf/doc/docx/xls/xlsx/zip）attachment 下载。
     *
     * @param stored 上传接口返回地址里 /file/view/ 之后的剩余路径（形如 2026/09/uuid.jpg，必填）
     * @return 文件字节流（Content-Type 按扩展名推断，图片 inline、非图片 attachment）；路径越界 code=403、文件不存在 code=404
     */
    @SaCheckLogin
    @GetMapping("/view/{*stored}")
    public ResponseEntity<byte[]> view(@PathVariable String stored, HttpServletRequest request) {
        log.info("用户[{}] 请求[查看文件 stored={}], IP地址为 {}", StpUtil.getLoginIdAsString(), stored, IPUtils.getClientIp(request));
        StoredFile file = fileService.load(stored);
        String contentType = file.getContentType();
        // 整改 M-27：图片保持 inline 预览；pdf/doc/docx/xls/xlsx/zip 等一律 attachment 强制下载，
        // 避免浏览器把上传内容当页面/脚本执行；filename 用服务端生成的安全名（原始名不回显到响应头，防响应头注入）
        boolean image = contentType != null && contentType.startsWith("image/");
        String disposition = (image ? "inline" : "attachment") + "; filename=\"" + file.getName() + "\"";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                // nosniff：禁止浏览器按内容猜测 MIME 类型（整改 M-27）
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400")
                .body(file.getContent());
    }
}
