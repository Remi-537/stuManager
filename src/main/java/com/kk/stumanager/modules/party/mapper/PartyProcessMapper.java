package com.kk.stumanager.modules.party.mapper;

import com.kk.stumanager.modules.party.entity.PartyProcess;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 流程数据访问层（手写 SQL）。SQL 在 resources/mapper/party/PartyProcessMapper.xml。
 *
 * 第 49 课状态机：0进行中 →(submit CAS) 1已提交待审 →(advance CAS) 2已通过已推进；
 * 打回联动 1→0。所有状态迁移都带期望值做 CAS——影响行数 0 = 并发已被改，Service 翻译为 400，
 * 杜绝双击"推进"连着完成两个阶段。流程行是审计数据，只 insert + 状态/完成字段 CAS，不删不改内容。
 */
@Mapper
public interface PartyProcessMapper {

    /** 插入一行流程记录（建档/递交申请的阶段1行、推进时开下一阶段行；正常业务路径状态恒置 0 进行中） */
    int insert(PartyProcess process);

    /**
     * 某学生"当前停留"的一行：stage_status IN (0,1)——进行中或已提交待审都算停留阶段。
     * M-10 排序与 Service.latestActiveRow / 列表 curFlowJoin 统一：stage 倒序、同阶段 id 倒序，理论上最多一行。
     */
    PartyProcess findCurrentByStudent(@Param("studentId") Long studentId);

    /** 某学生全部流程行（id 正序 = 阶段时间线；详情矩阵的五阶段状态回填用） */
    List<PartyProcess> findByStudent(@Param("studentId") Long studentId);

    /** 一批学生全部流程行（分页列表批量推导身份/终态，防 N+1） */
    List<PartyProcess> findByStudentIds(@Param("studentIds") List<Long> studentIds);

    /** 提交审核 CAS：0进行中 → 1已提交待审（带 id+期望状态双条件） */
    int updateSubmit(@Param("id") Long id);

    /** 推进 CAS：1已提交待审 → 2已通过已推进 + 回填完成日期/操作人/意见 */
    int updateAdvance(@Param("id") Long id,
                      @Param("completeDate") LocalDate completeDate,
                      @Param("approverId") Long approverId,
                      @Param("opinion") String opinion);

    /**
     * 打回联动 CAS：按停留行 id 的 1已提交待审 → 0进行中。
     * M-08：影响行数 0 = 阶段已被推进/不在待审态，Service 据此不发"已打回"通知，避免矛盾话术。
     */
    int revertToInProgress(@Param("id") Long id);

    /**
     * 存量语义归一（幂等）：旧"已完成"=1 的行升为 2（旧写入必带 complete_date，与"待审但没完成"天然可分）。
     * Service 初始化时执行一次。
     */
    int migrateLegacyCompleted();
}
