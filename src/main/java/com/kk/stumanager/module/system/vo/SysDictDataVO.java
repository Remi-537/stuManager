package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysDictData;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

@Data
public class SysDictDataVO {

    private Long id;
    private String dictCode;
    private String dictLabel;
    private String dictValue;
    private Integer sort;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;

    /** 实体 -> VO 转换 */
    public static SysDictDataVO from(SysDictData data) {
        SysDictDataVO vo = new SysDictDataVO();
        BeanUtils.copyProperties(data, vo);
        return vo;
    }

}
