package com.kk.stumanager.modules.notice.dto;

import lombok.Data;

/**
 * 公告分页查询（第 44 课⑥）。
 */
@Data
public class NoticeQuery {

    /** 标题关键字（可空，模糊） */
    /** 业务字段：keyword */
    private String keyword;

    /** 类型筛选（可空：1公告 2通知 3紧急） */
    /** 业务字段：noticeType */
    private Integer noticeType;

    /** 状态筛选（可空：0草稿 1已发布；学生端后端强制只看已发布） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 页码（可空默认 1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空默认 10，上限 100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /** @ignore 内部字段：Service 算好的可见学院范围（本院；admin=null 全量；学生查草稿=-1 恒不匹配） */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** @ignore 内部字段：只看"全校可见(college_id IS NULL) 或本院"由 XML 用该列配合 filterCollegeId 处理 */
    /** 业务字段：includeGlobal */
    private Boolean includeGlobal;

    /** @ignore 内部字段：Service 写入的分页偏移，前端勿传 */
    /** 业务字段：offset */
    private Long offset;
}
