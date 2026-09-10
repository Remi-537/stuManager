package com.kk.stumanager.modules.disc.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DiscAppeal {

    private Long id;

    private Long decisionId;

    private Long studentId;

    private String reason;

    private Integer status;

    private Long handleBy;

    private LocalDateTime handleTime;

    private String remark;

    private LocalDateTime createTime;
}
