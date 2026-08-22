package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysConfig;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统参数出参 VO。
 */
@Data
public class SysConfigVO {

    private Long id;
    private String configKey;
    private String configValue;
    private String remark;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换：BeanUtils 按"同名同类型"字段拷贝 */
    public static SysConfigVO from(SysConfig config) {
        SysConfigVO vo = new SysConfigVO();
        BeanUtils.copyProperties(config, vo);
        return vo;
    }
}
