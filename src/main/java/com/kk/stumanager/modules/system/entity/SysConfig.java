package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统参数实体：与 sys_config 表一一对应（KV 静态配置）。
 */
@Data
public class SysConfig {

    /** 主键 ID（自增，内部引用用） */
    private Long id;

    /** 参数键（唯一，业务引用键）：如 system.name；约定小写+点分段 */
    private String configKey;

    /** 参数值：普通字符串，前端按业务解读（如数字 '10'、开关 'true'） */
    private String configValue;

    /** 备注：说明这个参数是干什么的 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
