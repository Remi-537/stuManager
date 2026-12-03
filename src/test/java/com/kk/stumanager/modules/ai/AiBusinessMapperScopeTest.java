package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;

import com.kk.stumanager.modules.ai.business.*;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.util.*;

class AiBusinessMapperScopeTest {
    Configuration configuration() throws Exception {
        Configuration c = new Configuration();
        c.setMapUnderscoreToCamelCase(true);
        try (var in = getClass().getResourceAsStream("/mapper/ai/AiBusinessQueryMapper.xml")) {
            new XMLMapperBuilder(in, c, "mapper/ai/AiBusinessQueryMapper.xml", c.getSqlFragments())
                    .parse();
        }
        return c;
    }

    String sql(Configuration c, String name, AiBusinessModels.Scope scope) {
        Map<String, Object> args = new HashMap<>();
        args.put("scope", scope);
        args.put("keyword", "张三");
        args.put("studentNo", "20260001");
        args.put("offset", 0);
        args.put("limit", 21);
        args.put("id", 1L);
        return c.getMappedStatement(AiBusinessQueryMapper.class.getName() + "." + name)
                .getBoundSql(args)
                .getSql()
                .replaceAll("\\s+", " ");
    }

    @Test
    void everyStatementFailsClosedForNullOrEmptyScope() throws Exception {
        var c = configuration();
        for (String name :
                List.of(
                        "students",
                        "student",
                        "leaves",
                        "disciplines",
                        "effectiveDisciplineCount",
                        "awards",
                        "awardApplication",
                        "aidApplication")) {
            assertThat(sql(c, name, null)).contains("AND 1=0");
            assertThat(sql(c, name, new AiBusinessModels.Scope(false, null, List.of())))
                    .contains("AND 1=0");
            assertThat(sql(c, name, new AiBusinessModels.Scope(false, 9L, List.of())))
                    .contains("c.college_id=");
            assertThat(sql(c, name, new AiBusinessModels.Scope(false, null, List.of(7L))))
                    .contains("s.class_id IN");
            assertThat(sql(c, name, new AiBusinessModels.Scope(false, null, List.of(), 55L)))
                    .contains("s.user_id=?");
            assertThat(sql(c, name, new AiBusinessModels.Scope(false, null, List.of(), 55L)))
                    .contains("s.user_id=?");
            assertThat(sql(c, name, new AiBusinessModels.Scope(true, null, List.of())))
                    .contains("AND 1=1");
        }
    }

    @Test
    void projectionsNeverSelectSensitiveStudentFields() throws Exception {
        var c = configuration();
        for (String name :
                List.of(
                        "students",
                        "student",
                        "leaves",
                        "disciplines",
                        "effectiveDisciplineCount",
                        "awards",
                        "awardApplication",
                        "aidApplication")) {
            assertThat(
                            sql(c, name, new AiBusinessModels.Scope(true, null, List.of()))
                                    .toLowerCase())
                    .doesNotContain(
                            "phone", "bank", "id_card", "address", "attachment", "s.*", "u.*");
        }
    }
}
