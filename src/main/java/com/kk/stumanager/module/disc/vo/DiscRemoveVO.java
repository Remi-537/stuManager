package com.kk.stumanager.module.disc.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DiscRemoveVO {

    private Long id;

    private Long decisionId;

    /** 决定文号（JOIN disc_decision 带出） */
    private String decisionNo;

    private Long studentId;

    private String studentName;

    private String className;

    private String reason;

    private Integer status;

    private String statusText;

    private Long approveBy;

    private LocalDateTime approveTime;

    private String remark;

    private LocalDateTime createTime;
}
