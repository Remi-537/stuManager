package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;

import com.kk.stumanager.modules.ai.business.*;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;

import java.time.LocalDateTime;
import java.util.*;

/** Isolated in-memory MySQL-mode SQL tests; never connects to development/production databases. */
class AiBusinessSqlIntegrationTest {
    SqlSession session;
    AiBusinessQueryMapper mapper;
    final AiBusinessModels.Scope classOne = new AiBusinessModels.Scope(false, null, List.of(10L));

    @BeforeEach
    void database() throws Exception {
        JdbcDataSource data = new JdbcDataSource();
        data.setURL("jdbc:h2:mem:ai_" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        try (var connection = data.getConnection();
                var sql = connection.createStatement()) {
            for (String ddl :
                    List.of(
                            "CREATE TABLE sys_user(id BIGINT PRIMARY KEY,user_no VARCHAR,username"
                                    + " VARCHAR,deleted INT,status INT,phone VARCHAR)",
                            "CREATE TABLE stu_student(id BIGINT PRIMARY KEY,user_id BIGINT,class_id"
                                    + " BIGINT,name VARCHAR,deleted INT,status INT,contact_address"
                                    + " VARCHAR)",
                            "CREATE TABLE edu_class(id BIGINT PRIMARY KEY,college_id"
                                    + " BIGINT,class_name VARCHAR,deleted INT)",
                            "CREATE TABLE edu_college(id BIGINT PRIMARY KEY,college_name"
                                    + " VARCHAR,deleted INT)",
                            "CREATE TABLE apt_building(id BIGINT PRIMARY KEY,building_name"
                                    + " VARCHAR,deleted INT)",
                            "CREATE TABLE apt_room(id BIGINT PRIMARY KEY,building_id BIGINT,room_no"
                                    + " VARCHAR,deleted INT)",
                            "CREATE TABLE apt_bed(id BIGINT PRIMARY KEY,room_id BIGINT,student_id"
                                    + " BIGINT,status INT)",
                            "CREATE TABLE leave_apply(id BIGINT PRIMARY KEY,student_id"
                                    + " BIGINT,leave_type VARCHAR,start_time TIMESTAMP,end_time"
                                    + " TIMESTAMP,reason VARCHAR,status INT,deleted INT)",
                            "CREATE TABLE disc_case(id BIGINT PRIMARY KEY,student_id"
                                    + " BIGINT,occur_time TIMESTAMP,description VARCHAR,status"
                                    + " INT,deleted INT)",
                            "CREATE TABLE disc_decision(id BIGINT PRIMARY KEY,case_id"
                                    + " BIGINT,disc_level INT,decision_date DATE,status INT)",
                            "CREATE TABLE award_item(id BIGINT PRIMARY KEY,item_name"
                                + " VARCHAR,academic_year VARCHAR,item_type INT,status INT,deleted"
                                + " INT)",
                            "CREATE TABLE award_application(id BIGINT PRIMARY KEY,item_id"
                                    + " BIGINT,student_id BIGINT,status INT,deleted INT,apply_time"
                                    + " TIMESTAMP)",
                            "CREATE TABLE aid_fund_item(id BIGINT PRIMARY KEY,item_name"
                                    + " VARCHAR,academic_year VARCHAR,deleted INT)",
                            "CREATE TABLE aid_application(id BIGINT PRIMARY KEY,fund_item_id"
                                    + " BIGINT,student_id BIGINT,status INT,deleted"
                                    + " INT)")) sql.execute(ddl);
            for (String insert :
                    List.of(
                            "INSERT INTO sys_user"
                                + " VALUES(1,'20260001','s1',0,0,'13800138000'),(2,'20260002','s2',0,0,'13900139000')",
                            "INSERT INTO stu_student"
                                    + " VALUES(1,1,10,'张三',0,0,'家庭地址'),(2,2,20,'张三',0,0,'其他地址')",
                            "INSERT INTO edu_college VALUES(1,'一院',0),(2,'二院',0)",
                            "INSERT INTO edu_class VALUES(10,1,'一班',0),(20,2,'二班',0)",
                            "INSERT INTO apt_building VALUES(1,'3号楼',0)",
                            "INSERT INTO apt_room VALUES(1,1,'401',0)",
                            "INSERT INTO apt_bed VALUES(1,1,1,0)",
                            "INSERT INTO leave_apply VALUES(1,1,'sick','2026-11-30"
                                    + " 12:00:00','2026-12-02"
                                    + " 12:00:00','因病请假',3,0),(2,2,'personal','2026-12-01"
                                    + " 08:00:00','2026-12-01"
                                    + " 18:00:00','跨院记录',3,0),(3,1,'sick','2026-12-03"
                                    + " 08:00:00','2026-12-03 18:00:00','明日之后',3,0)",
                            "INSERT INTO disc_case VALUES(1,1,'2026-11-01"
                                + " 08:00:00','事件描述',1,0),(2,2,'2026-11-01 08:00:00','跨院事件',1,0)",
                            "INSERT INTO disc_decision"
                                + " VALUES(1,1,1,'2026-11-01',1),(2,1,2,'2026-11-02',0),(3,2,1,'2026-11-01',1)",
                            "INSERT INTO award_item VALUES(1,'奖项','2026-2027',2,2,0)",
                            "INSERT INTO award_application VALUES(1,1,1,2,0,'2026-12-01"
                                    + " 08:00:00'),(2,1,1,0,0,'2026-12-01"
                                    + " 09:00:00'),(3,1,2,2,0,'2026-12-01 08:00:00')",
                            "INSERT INTO aid_fund_item VALUES(1,'资助','2026-2027',0)",
                            "INSERT INTO aid_application VALUES(1,1,1,0,0),(2,1,2,0,0)"))
                sql.execute(insert);
        }
        Configuration configuration =
                new Configuration(new Environment("test", new JdbcTransactionFactory(), data));
        configuration.setMapUnderscoreToCamelCase(true);
        try (var in = getClass().getResourceAsStream("/mapper/ai/AiBusinessQueryMapper.xml")) {
            new XMLMapperBuilder(
                            in,
                            configuration,
                            "mapper/ai/AiBusinessQueryMapper.xml",
                            configuration.getSqlFragments())
                    .parse();
        }
        session = new SqlSessionFactoryBuilder().build(configuration).openSession();
        mapper = session.getMapper(AiBusinessQueryMapper.class);
    }

    @AfterEach
    void close() {
        if (session != null) {
            session.getConnection();
            session.close();
        }
    }

    @Test
    void studentLookupAndDormUseScopedCanonicalAssignment() {
        var students = mapper.students(classOne, "张三", null);
        assertThat(students).hasSize(1);
        assertThat(students.get(0).getStudentNo()).isEqualTo("20260001");
        assertThat(students.get(0).getRoomNo()).isEqualTo("401");
        assertThat(mapper.student(classOne, "20260002")).isNull();
        assertThat(mapper.students(new AiBusinessModels.Scope(false, null, List.of()), "张三", null))
                .isEmpty();
    }

    @Test
    void leaveOverlapIncludesMultiDayApprovedAbsenceButNotOtherCollege() {
        var records =
                mapper.leaves(
                        classOne,
                        null,
                        LocalDateTime.of(2026, 12, 1, 0, 0),
                        LocalDateTime.of(2026, 12, 2, 0, 0),
                        3,
                        0,
                        21);
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getReason()).isEqualTo("因病请假");
    }

    @Test
    void laterDraftSupersedesHistoricalEffectiveDecision() {
        var effective = mapper.disciplines(classOne, "20260001", 1, 0, 21);
        assertThat(mapper.effectiveDisciplineCount(classOne, "20260001")).isZero();
        assertThat(mapper.effectiveDisciplineCount(classOne, "20260002")).isZero();
        assertThat(effective).isEmpty();
        assertThat(mapper.disciplines(classOne, "20260001", null, 0, 21).get(0).getDecisionStatus())
                .isEqualTo(0);
    }

    @Test
    void awardsExcludeUnapprovedAndCrossScopeApplications() {
        assertThat(mapper.awards(classOne, "20260001", "2026-2027", 0, 21)).hasSize(1);
        assertThat(mapper.awards(classOne, "20260002", null, 0, 21)).isEmpty();
        assertThat(mapper.awardApplication(classOne, 3L)).isNull();
        assertThat(mapper.aidApplication(classOne, 1L).getStudentNo()).isEqualTo("20260001");
        assertThat(mapper.aidApplication(classOne, 2L)).isNull();
    }
}
