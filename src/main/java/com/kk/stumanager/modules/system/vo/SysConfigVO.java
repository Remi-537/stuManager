package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.modules.system.entity.SysConfig;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统参数响应模型
 *
 * 系统维护模块系统参数出参 VO：用于参数分页列表、详情与按键读取接口。
 */
@Data
public class SysConfigVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 参数键（全局唯一，不可修改）：如 system.name / leave.maxDays */
    /** 业务字段：configKey */
    private String configKey;
    /** 参数值（可空）：普通字符串，前端按业务解读（如数字 '10'、开关 'true'） */
    /** 业务字段：configValue */
    private String configValue;
    /** 备注（可空）：说明该参数的用途 */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换：BeanUtils 按"同名同类型"字段拷贝 */
    public static SysConfigVO from(SysConfig config) {
        SysConfigVO vo = new SysConfigVO();
        BeanUtils.copyProperties(config, vo);
        return vo;
    }
}
