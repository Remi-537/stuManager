package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysConfig;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统参数响应模型
 *
 * <p>系统维护模块系统参数出参 VO：用于参数分页列表、详情与按键读取接口。</p>
 */
@Data
public class SysConfigVO {

    /** 主键 ID（来自 sys_config.id，不会为 null；仅内部引用用） */
    private Long id;
    /** 参数键（来自 sys_config.config_key，全局唯一，不会为 null）：如 system.name / system.pageSize / leave.maxDays；业务引用键，不可修改 */
    private String configKey;
    /** 参数值（来自 sys_config.config_value，可为 null）：普通字符串，前端按业务解读（如数字 '10'、开关 'true'） */
    private String configValue;
    /** 备注（来自 sys_config.remark，可为 null）：说明该参数的用途 */
    private String remark;
    /** 创建时间（来自 sys_config.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601） */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换：BeanUtils 按"同名同类型"字段拷贝 */
    public static SysConfigVO from(SysConfig config) {
        SysConfigVO vo = new SysConfigVO();
        BeanUtils.copyProperties(config, vo);
        return vo;
    }
}
