package com.kk.stumanager.module.party.mapper;

import com.kk.stumanager.module.party.entity.PartyProcess;

// ============================================================
// 第 17 课 · 流程 Mapper 接口
// 接口声明已写好；4 个方法签名由你写。
// 【知识点】updateComplete 只回填"完成字段"（不走 update 全字段——
//   流程行是审计数据，改内容 = 改历史，只允许补完成信息）。
// ============================================================
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

@Mapper
public interface PartyProcessMapper {

    // 插入一行流程记录（建档时 stage1 行 / 推进时下一阶段行）
    // int insert(PartyProcess process);

    // 某学生"进行中"的那一行（stage_status=0；推进时先找它）
    // PartyProcess findCurrentByStudent(@Param("studentId") Long studentId);

    // 完成当前行：回填 完成日期/操作人/意见，并置状态为已完成(1)
    // int updateComplete(@Param("id") Long id,
    //                    @Param("completeDate") LocalDate completeDate,
    //                    @Param("approverId") Long approverId,
    //                    @Param("opinion") String opinion);
}
