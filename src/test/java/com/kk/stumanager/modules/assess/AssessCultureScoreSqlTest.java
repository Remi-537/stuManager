package com.kk.stumanager.modules.assess;

import com.kk.stumanager.modules.assess.entity.AssessCultureScore;
import com.kk.stumanager.modules.assess.mapper.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class AssessCultureScoreSqlTest {
    @Test
    void uniqueYearUpsertAndHistoryIncludeCultureWithoutPuAndHonorScope() throws Exception {
        var data = new JdbcDataSource(); data.setURL("jdbc:h2:mem:culture_" + UUID.randomUUID() + ";MODE=MySQL");
        try (var connection = data.getConnection(); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE assess_culture_score(student_id BIGINT,academic_year VARCHAR(9),score DECIMAL(10,2),updated_by BIGINT,create_time TIMESTAMP,update_time TIMESTAMP,PRIMARY KEY(student_id,academic_year),CHECK(score>=0))");
            sql.execute("CREATE TABLE stu_student(id BIGINT,user_id BIGINT,name VARCHAR,class_id BIGINT,deleted INT,status INT)");
            sql.execute("CREATE TABLE sys_user(id BIGINT,user_no VARCHAR,username VARCHAR)");
            sql.execute("CREATE TABLE edu_class(id BIGINT,class_name VARCHAR,college_id BIGINT,deleted INT)");
            sql.execute("CREATE TABLE edu_college(id BIGINT,college_name VARCHAR)");
            sql.execute("CREATE TABLE pu_import(student_id BIGINT,status INT,academic_year VARCHAR)");
            sql.execute("INSERT INTO stu_student VALUES(1,10,'学生一',7,0,0),(2,20,'学生二',9,0,0)");
            sql.execute("INSERT INTO sys_user VALUES(10,'20260001','u1'),(20,'20260002','u2')");
            sql.execute("INSERT INTO edu_class VALUES(7,'班级一',8,0),(9,'班级二',10,0)");
            sql.execute("INSERT INTO pu_import VALUES(1,3,'2023-2024'),(1,3,'2026-2027'),(2,3,'2020-2021')");
            var config = new Configuration(new Environment("test",new JdbcTransactionFactory(),data));
            config.setMapUnderscoreToCamelCase(true);
            for (String name : List.of("AssessCultureScoreMapper","AssessPuQueryMapper")) {
                String resource = "/mapper/assess/" + name + ".xml";
                try (var xml = getClass().getResourceAsStream(resource)) {
                    new XMLMapperBuilder(xml,config,resource,config.getSqlFragments()).parse();
                }
            }
            // H2 不模拟 MySQL 的排序规则冲突，另校验真实查询保留两侧字符转换。
            var parameters = new HashMap<String,Object>();
            parameters.put("collegeId",null); parameters.put("classIds",null); parameters.put("userId",null);
            String yearQuery = config.getMappedStatement(AssessPuQueryMapper.class.getName()+".findAcademicYearsByScope")
                    .getBoundSql(parameters).getSql();
            assertThat(yearQuery).contains("TRIM(CAST(i.academic_year AS CHAR(20))) AS academic_year",
                    "TRIM(CAST(b.academic_year AS CHAR(20))) AS academic_year");
            try (var session = new SqlSessionFactoryBuilder().build(config).openSession()) {
                var culture = session.getMapper(AssessCultureScoreMapper.class);
                var queries = session.getMapper(AssessPuQueryMapper.class);
                var value = new AssessCultureScore(); value.setStudentId(1L); value.setAcademicYear("2025-2026");
                value.setScore(BigDecimal.ZERO); value.setUpdatedBy(100L); culture.upsert(value);
                assertThat(culture.findByStudents("2025-2026",List.of(1L))).hasSize(1);
                value.setScore(new BigDecimal("88.25")); value.setUpdatedBy(101L); culture.upsert(value);
                var rows = culture.findByStudents("2025-2026",List.of(1L));
                assertThat(rows).hasSize(1);
                assertThat(rows.get(0).getScore()).isEqualByComparingTo("88.25");
                assertThat(rows.get(0).getUpdatedBy()).isEqualTo(101L);
                assertThat(rows.get(0).getUpdateTime()).isNotNull();
                value.setAcademicYear("2026-2027"); value.setScore(new BigDecimal("90")); culture.upsert(value);
                value.setStudentId(2L); value.setAcademicYear("2024-2025"); culture.upsert(value);
                assertThat(culture.findByStudents("2025-2026",List.of(2L))).isEmpty();
                assertThat(culture.findByStudents("2026-2027",List.of(1L)).get(0).getScore()).isEqualByComparingTo("90");
                assertThat(queries.findAcademicYearsByScope(null,List.of(7L),null))
                        .containsExactly("2026-2027","2025-2026","2023-2024");
                assertThat(queries.findAcademicYearsByScope(8L,null,null)).doesNotContain("2024-2025");
                assertThat(queries.findAcademicYearsByScope(null,null,20L)).containsExactly("2024-2025","2020-2021");
                assertThat(queries.findRosterByScope(null,List.of(7L),null)).extracting(r -> r.getStudentId()).containsExactly(1L);
            }
        }
    }
}
