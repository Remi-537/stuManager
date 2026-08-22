package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysOperLog;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 操作日志出参 VO。
 */
@Data
public class SysOperLogVO {

    private Long id;
    private Long userId;
    private String username;
    private String module;
    private String action;
    private String method;
    private String params;
    private String ip;
    private Integer result;
    private String errorMsg;
    private Long costTime;
    private LocalDateTime createTime;

    public static SysOperLogVO from(SysOperLog log) {
        SysOperLogVO vo = new SysOperLogVO();
        BeanUtils.copyProperties(log, vo);
        return vo;
    }
}
