package com.kk.stumanager.modules.system.vo;

import com.kk.stumanager.modules.system.entity.SysDictData;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统字典数据响应模型
 *
 * 系统维护模块字典数据出参 VO：用于字典数据分页列表、详情与下拉选项接口。
 */
@Data
public class SysDictDataVO {

    /** 主键 ID */
    /** 记录ID */
    private Long id;
    /** 所属类型编码（不可修改）：如 gender / leave_type */
    /** 业务字段：dictCode */
    private String dictCode;
    /** 展示标签（如 男） */
    /** 业务字段：dictLabel */
    private String dictLabel;
    /** 存储值（同类型下唯一，不可修改）：如 0/1 或 sick/personal */
    /** 业务字段：dictValue */
    private String dictValue;
    /** 显示排序（同类型内按此升序） */
    /** 显示顺序 */
    private Integer sort;
    /** 状态：0正常 1停用（下拉选项接口只返回 0） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;
    /** 备注（可空） */
    /** 备注 */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换 */
    public static SysDictDataVO from(SysDictData data) {
        SysDictDataVO vo = new SysDictDataVO();
        BeanUtils.copyProperties(data, vo);
        return vo;
    }

}
