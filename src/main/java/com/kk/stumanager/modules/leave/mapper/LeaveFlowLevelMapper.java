package com.kk.stumanager.modules.leave.mapper;

import com.kk.stumanager.modules.leave.entity.LeaveFlowLevel;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 请假审批层级配置数据访问层。
 *
 * 配置是"覆盖式保存"（全量替换）：一次配置就是一个有序列表，
 * 逐条 update 反而容易留下被删掉的旧级别 —— 见 LeaveFlowLevelServiceImpl.replaceLevels。
 */
@Mapper
public interface LeaveFlowLevelMapper {

    /** 全部层级，按 level_no 升序 */
    List<LeaveFlowLevel> findAllOrderByLevelNo();

    /** 清空配置（配合 insert 组成覆盖式保存，同事务） */
    int deleteAll();

    /** 新增一条层级 */
    int insert(LeaveFlowLevel level);
}
