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
}
