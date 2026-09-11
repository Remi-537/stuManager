package com.kk.stumanager.modules.file.storage;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 待回显的文件内容（Service → Controller 的中转对象，不进 API 文档）。
 *
 * 为什么一次读进内存而不是一路流式传下去：本项目单文件上限 10MB（file.max-size），
 * 全量读入最简单也最不容易出"流没关"的连接泄漏；真要做大文件（视频）再换 Resource/流式。
 */
@Getter
@RequiredArgsConstructor
public class StoredFile {

    /** 下载时展示的文件名（取自存储路径的末段） */
    private final String name;

    /** MIME 类型（按扩展名推断，如 image/png） */
    private final String contentType;

    /** 文件字节内容 */
    private final byte[] content;
}
