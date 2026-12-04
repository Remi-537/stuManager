package com.kk.stumanager.modules.pu;

import com.kk.stumanager.modules.pu.dto.PuImportQuery;
import com.kk.stumanager.modules.pu.mapper.PuImportMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class PuReviewListSqlTest {
    @Test
    void teacherListAndCountExcludeFailedButStudentHistoryKeepsFailure() throws Exception {
        var data = new JdbcDataSource(); data.setURL("jdbc:h2:mem:pu_" + UUID.randomUUID() + ";MODE=MySQL");
        try (var connection = data.getConnection(); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE pu_import(id BIGINT,student_id BIGINT,user_id BIGINT,academic_year VARCHAR,file_url VARCHAR,file_name VARCHAR,file_size INT,status INT,total_pu DECIMAL,detected_year VARCHAR,detected_name VARCHAR,detected_no VARCHAR,identity_status INT,identity_message VARCHAR,raw_result VARCHAR,error_message VARCHAR,review_remark VARCHAR,reviewer_id BIGINT,review_time TIMESTAMP,attempt_count INT,create_time TIMESTAMP,update_time TIMESTAMP)");
            sql.execute("CREATE TABLE stu_student(id BIGINT,user_id BIGINT,name VARCHAR,class_id BIGINT)");
            sql.execute("CREATE TABLE sys_user(id BIGINT,user_no VARCHAR,username VARCHAR)");
            sql.execute("CREATE TABLE edu_class(id BIGINT,class_name VARCHAR,college_id BIGINT)");
            sql.execute("CREATE TABLE edu_college(id BIGINT,college_name VARCHAR)");
            sql.execute("INSERT INTO stu_student VALUES(10,20,'测试学生',30)");
            sql.execute("INSERT INTO sys_user VALUES(20,'20260001','20260001')");
            sql.execute("INSERT INTO edu_class VALUES(30,'测试班级',40)");
            for (int status = 0; status <= 6; status++) sql.execute("INSERT INTO pu_import(id,student_id,status,academic_year) VALUES(" + (status+1) + ",10," + status + ",'2026-2027')");
            var config = new Configuration(new Environment("test", new JdbcTransactionFactory(), data));
            config.setMapUnderscoreToCamelCase(true);
            try (var xml = getClass().getResourceAsStream("/mapper/pu/PuImportMapper.xml")) {
                new XMLMapperBuilder(xml, config, "mapper/pu/PuImportMapper.xml", config.getSqlFragments()).parse();
            }
            try (var session = new SqlSessionFactoryBuilder().build(config).openSession()) {
                var mapper = session.getMapper(PuImportMapper.class);
                var query = new PuImportQuery(); query.setPageSize(10); query.setOffset(0L);
                assertThat(mapper.countPage(query)).isEqualTo(6);
                assertThat(mapper.findPage(query)).extracting(row -> row.getStatus()).doesNotContain(5);
                query.setStatus(5);
                assertThat(mapper.countPage(query)).isZero(); assertThat(mapper.findPage(query)).isEmpty();
                query.setStatus(2); assertThat(mapper.countPage(query)).isEqualTo(1);
                assertThat(mapper.findPage(query)).extracting(row -> row.getStatus()).containsExactly(2);
                assertThat(mapper.findMy(10L, null)).extracting(row -> row.getStatus()).contains(5);
                assertThat(mapper.findVOById(6L).getStatus()).isEqualTo(5);
            }
        }
    }
}
