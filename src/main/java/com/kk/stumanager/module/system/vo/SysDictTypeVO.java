package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysDictType;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 字典类型出参 VO。
 */
@Data
public class SysDictTypeVO {

    private Long id;
    private String dictCode;
    private String dictName;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换（照 SysRoleVO.from 抄） */
    public static SysDictTypeVO from(SysDictType dictType) {
        SysDictTypeVO vo = new SysDictTypeVO();
        BeanUtils.copyProperties(dictType, vo);
        return vo;
    }
}
