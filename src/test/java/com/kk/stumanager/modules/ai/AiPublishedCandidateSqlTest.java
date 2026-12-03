package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;

import com.kk.stumanager.modules.ai.mapper.AiKnowledgeChunkMapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import java.util.*;

class AiPublishedCandidateSqlTest {
    @Test
    void publicationIsFilteredBeforeLimitForVectorsAndKeyword() throws Exception {
        var data = new JdbcDataSource();
        data.setURL("jdbc:h2:mem:pub_" + UUID.randomUUID() + ";MODE=MySQL");
        try (var conn = data.getConnection();
                var sql = conn.createStatement()) {
            sql.execute(
                    "CREATE TABLE ai_knowledge_doc(id BIGINT,deleted INT,status INT,chat_published"
                        + " INT)");
            sql.execute(
                    "CREATE TABLE ai_knowledge_chunk(id BIGINT,doc_id BIGINT,chunk_index"
                        + " INT,content VARCHAR,char_count INT,vector_id VARCHAR,embedding"
                        + " VARBINARY,embedding_status INT,deleted INT)");
            sql.execute(
                    "INSERT INTO ai_knowledge_doc VALUES(1,0,2,0),(2,0,2,1),(3,1,2,1),(4,0,1,1)");
            sql.execute(
                    "INSERT INTO ai_knowledge_chunk"
                        + " VALUES(1,1,0,'请假草稿',4,'c1',X'00000000',1,0),(2,2,0,'请假公开',4,'c2',X'00000000',1,0),(3,3,0,'请假删除',4,'c3',X'00000000',1,0),(4,4,0,'请假处理中',5,'c4',X'00000000',1,0)");
            var c = new Configuration(new Environment("test", new JdbcTransactionFactory(), data));
            c.setMapUnderscoreToCamelCase(true);
            try (var in = getClass().getResourceAsStream("/mapper/ai/AiKnowledgeChunkMapper.xml")) {
                new XMLMapperBuilder(
                                in, c, "mapper/ai/AiKnowledgeChunkMapper.xml", c.getSqlFragments())
                        .parse();
            }
            try (var session = new SqlSessionFactoryBuilder().build(c).openSession()) {
                var mapper = session.getMapper(AiKnowledgeChunkMapper.class);
                assertThat(mapper.findPublishedVectors(1))
                        .extracting(v -> v.getDocId())
                        .containsExactly(2L);
                assertThat(mapper.searchPublishedByKeyword("请假", 1))
                        .extracting(v -> v.getDocId())
                        .containsExactly(2L);
                assertThat(mapper.findVectors(1)).extracting(v -> v.getDocId()).containsExactly(1L);
                assertThat(mapper.searchByKeyword("请假", 1))
                        .extracting(v -> v.getDocId())
                        .containsExactly(1L);
            }
        }
    }
}
