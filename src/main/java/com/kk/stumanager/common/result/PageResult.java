package com.kk.stumanager.common.result;

import lombok.Data;

import java.util.List;

/**
 * 分页结果（通用，所有分页接口共用）。
 *
 * <p>第 7 课知识点：分页必须返回"总数 + 当前页数据"两个东西——
 * 前端分页组件（el-pagination）需要 total 显示总条数、算总页数；
 * records 只承载当前页数据，避免一次拉全量。</p>
 */
@Data
public class PageResult<T> {

    /** 总条数（用于分页组件） */
    private long total;

    /** 当前页数据 */
    private List<T> records;

    public PageResult() {
    }

    public PageResult(long total, List<T> records) {
        this.total = total;
        this.records = records;
    }
}
