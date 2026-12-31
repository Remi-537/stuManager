package com.kk.stumanager.modules.system.vo;

import java.util.List;

/** 操作与登录视图的聚合数据。 */
public record AuditStatsVO(List<Bucket> trend, List<HeatCell> heat, List<TimelineEntry> timeline, int nowSec) {

    public record Bucket(String bucket, long total, long failed) {
    }

    public record HeatCell(int dow, int hour, long total, long failed) {
    }

    public record TimelineEntry(String module, int startSec, long count, long failed, long maxCost) {
    }
}
