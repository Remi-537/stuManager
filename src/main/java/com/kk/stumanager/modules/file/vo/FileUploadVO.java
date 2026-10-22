package com.kk.stumanager.modules.file.vo;

import lombok.Data;

/**
 * 文件上传结果。
 */
@Data
public class FileUploadVO {

    /** 访问地址：local 模式为 /api-dev/file/view/2026/09/xxx.jpg；oss 模式为 bucket 域名或自定义域名地址 */
    /** 业务字段：url */
    private String url;

    /** 原始文件名（已消毒：去掉浏览器可能带的假路径与非法字符，仅用于展示与原样下载） */
    /** 姓名 */
    private String name;

    /** 文件大小（字节） */
    /** 业务字段：size */
    private Long size;
}
