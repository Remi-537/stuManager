package com.kk.stumanager.modules.file.service;

import com.kk.stumanager.modules.file.storage.StoredFile;
import com.kk.stumanager.modules.file.vo.FileUploadVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件业务接口（第 44 课：本地磁盘 / 阿里云 OSS 双模式上传）。
 *
 * 与项目其他模块一样「接口 + impl」：Controller 只依赖接口，
 * 换存储（local ↔ oss）改配置不改调用方代码。
 */
public interface FileService {

    /** 上传文件（扩展名白名单 + 大小上限 + 文件名消毒，按 file.storage 落本地或 OSS） */
    FileUploadVO upload(MultipartFile file);

    /** 读回已上传文件（仅 local 模式；防路径穿越，只允许 uploads 目录内的相对路径） */
    StoredFile load(String stored);

    /**
     * 保存**服务端生成**的字节内容（第 60 课：活动签到二维码 PNG），返回可访问地址。
     *
     * <p>为什么要走 FileService 而不是在业务模块自己写文件？落盘路径规则（日期目录 + UUID + 扩展名）、
     * local/OSS 双模式、回显地址拼接这三件事只应该有一份实现——
     * 业务模块自己拼路径，切到 OSS 时就会漏掉那半边。
     *
     * @param content      文件字节（非空）
     * @param extension    扩展名（不含点，如 png；必须在白名单内）
     * @param originalName 仅用于日志与 OSS 元数据展示的名字
     * @return 可访问地址（local = context-path + /file/view/xxx；oss = 公网地址）
     */
    String storeGenerated(byte[] content, String extension, String originalName);
}
