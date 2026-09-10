package com.kk.stumanager.modules.disc.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DiscRemove {

    private Long id;

    private Long decisionId;

    private Long studentId;

    private String reason;

    private Integer status;

    private Long approveBy;

    private LocalDateTime approveTime;

    private String remark;

    private LocalDateTime createTime;
}
