package com.kk.stumanager.modules.ai.business;

import static com.kk.stumanager.modules.ai.business.AiBusinessModels.*;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AiBusinessQueryMapper {
    List<Student> students(
            @Param("scope") Scope scope,
            @Param("keyword") String keyword,
            @Param("className") String className);

    Student student(@Param("scope") Scope scope, @Param("studentNo") String studentNo);

    List<Leave> leaves(
            @Param("scope") Scope scope,
            @Param("studentNo") String studentNo,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("status") Integer status,
            @Param("offset") int offset,
            @Param("limit") int limit);

    List<Discipline> disciplines(
            @Param("scope") Scope scope,
            @Param("studentNo") String studentNo,
            @Param("status") Integer status,
            @Param("offset") int offset,
            @Param("limit") int limit);

    long effectiveDisciplineCount(
            @Param("scope") Scope scope, @Param("studentNo") String studentNo);

    List<Award> awards(
            @Param("scope") Scope scope,
            @Param("studentNo") String studentNo,
            @Param("academicYear") String academicYear,
            @Param("offset") int offset,
            @Param("limit") int limit);

    Application awardApplication(@Param("scope") Scope scope, @Param("id") Long id);

    Application aidApplication(@Param("scope") Scope scope, @Param("id") Long id);
}
