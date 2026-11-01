package com.kk.stumanager.modules.ai.tool;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * AI 只读查询 Mapper（专供工具调用，不对外暴露 Controller）。
 *
 * 【隐私第一原则】SQL 只 SELECT 白名单列：
 * 姓名 / 学号 / 班级 / 学院 / 请假类型 / 状态 / 起止时间 / 天数。
 * 手机号、身份证、住址、请假事由一律不查 —— 从数据源头杜绝泄露，
 * 而不是指望模型"不要说出来"。
 */
@Mapper
public interface AiLeaveQueryMapper {

    /** 学生本人档案 id（用于"学生只能查自己"的范围收口）；非学生返回 null */
    Long findStudentIdByUserId(@Param("userId") Long userId);

    /** 辅导员所带班级 id 集合（空集合由调用方按"无权限"处理，不能当成全量） */
    List<Long> findCounselorClassIds(@Param("userId") Long userId);

    /**
     * 按数据范围查询请假记录（只读白名单投影）。
     *
     * @param allScope  true = admin 全量；其余情况必须命中 studentId / classIds / collegeId 之一
     */
    List<Map<String, Object>> findLeaves(@Param("studentName") String studentName,
                                         @Param("className") String className,
                                         @Param("status") Integer status,
                                         @Param("startDate") String startDate,
                                         @Param("endDate") String endDate,
                                         @Param("allScope") boolean allScope,
                                         @Param("collegeId") Long collegeId,
                                         @Param("classIds") List<Long> classIds,
                                         @Param("studentId") Long studentId,
                                         @Param("limit") Integer limit);
}
