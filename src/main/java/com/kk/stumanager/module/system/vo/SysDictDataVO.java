package com.kk.stumanager.module.system.vo;

import com.kk.stumanager.module.system.entity.SysDictData;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 系统字典数据响应模型
 *
 * <p>系统维护模块字典数据出参 VO：用于字典数据分页列表、详情与下拉选项接口。</p>
 */
@Data
public class SysDictDataVO {

    /** 主键 ID（来自 sys_dict_data.id，不会为 null） */
    private Long id;
    /** 所属类型编码（来自 sys_dict_data.dict_code，关联 sys_dict_type.dict_code，不会为 null）：如 gender / leave_type；业务引用键，不可修改 */
    private String dictCode;
    /** 展示标签（来自 sys_dict_data.dict_label，不会为 null）：如 男 */
    private String dictLabel;
    /** 存储值（来自 sys_dict_data.dict_value，同类型下唯一，不会为 null）：如 0/1 或 sick/personal；业务引用键，不可修改 */
    private String dictValue;
    /** 显示排序（来自 sys_dict_data.sort，不会为 null；同类型内按此升序） */
    private Integer sort;
    /** 状态：0正常 1停用（来自 sys_dict_data.status，不会为 null；下拉选项接口只返回 0 的数据） */
    private Integer status;
    /** 备注（来自 sys_dict_data.remark，可为 null） */
    private String remark;
    /** 创建时间（来自 sys_dict_data.create_time，不会为 null）：格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601） */
    private LocalDateTime createTime;

    /** 实体 -> VO 转换 */
    public static SysDictDataVO from(SysDictData data) {
        SysDictDataVO vo = new SysDictDataVO();
        BeanUtils.copyProperties(data, vo);
        return vo;
    }

}
