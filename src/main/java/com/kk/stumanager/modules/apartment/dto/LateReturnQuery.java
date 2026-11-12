package com.kk.stumanager.modules.apartment.dto;

import lombok.Data;

import java.time.LocalDate;

/** 晚归记录分页查询条件（晚归日期闭区间）。 */
@Data
public class LateReturnQuery {
    /** 学号 / 姓名 / 班级 / 宿舍关键字 */
    private String keyword;

    /** 晚归日期起（含） */
    private LocalDate dateFrom;

    /** 晚归日期止（含） */
    private LocalDate dateTo;

    /** 页码，默认 1 */
    private Integer pageNum;

    /** 每页条数，默认 10，最大 100 */
    private Integer pageSize;
}
