package com.kk.stumanager.modules.party.mapper;

import com.kk.stumanager.modules.party.entity.PartyProcess;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 流程数据访问层（手写 SQL）。SQL 在 resources/mapper/party/PartyProcessMapper.xml。
 * updateComplete 只回填"完成字段"——流程行是审计数据，改内容 = 改历史，只允许补完成信息。
 */
@Mapper
public interface PartyProcessMapper {

    /** 插入一行流程记录（建档时 stage1 行 / 推进时下一阶段行） */
    int insert(PartyProcess process);

    /** 某学生"进行中"的那一行（stage_status=0；推进时先找它） */
    PartyProcess findCurrentByStudent(@Param("studentId") Long studentId);

    /** 某学生全部流程行（id 正序 = 阶段时间线；与 AidReviewMapper.findByBiz 同款留痕查询） */
    List<PartyProcess> findByStudent(@Param("studentId") Long studentId);

    /** 完成当前行：回填 完成日期/操作人/意见，并置状态为已完成(1) */
    int updateComplete(@Param("id") Long id,
                       @Param("completeDate") LocalDate completeDate,
                       @Param("approverId") Long approverId,
                       @Param("opinion") String opinion);
}
