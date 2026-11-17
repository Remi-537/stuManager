package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.apartment.service.ApartmentService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.entity.StudentPoliticalStatus;
import com.kk.stumanager.modules.student.mapper.*;
import com.kk.stumanager.modules.student.service.impl.StuStudentServiceImpl;
import com.kk.stumanager.modules.system.service.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StudentPoliticalStatusPersistenceTest {
    private final StuStudentMapper mapper = mock(StuStudentMapper.class);
    private final StuStudentServiceImpl service = new StuStudentServiceImpl(mapper,
            mock(EduClassMapper.class), mock(EduCollegeMapper.class), mock(EduMajorMapper.class),
            mock(SysUserService.class), mock(SysRoleService.class), mock(ApartmentService.class), mock(StuArchiveLogMapper.class));

    @Test
    void syncOnlyChangesDedicatedPoliticalColumnAndNeverWritesWholeProfile() {
        StuStudent student = new StuStudent(); student.setId(1L); student.setDeleted(0);
        when(mapper.findByIdAny(1L)).thenReturn(student);
        service.syncPartyPoliticalStatus(1L, false);
        service.syncPartyPoliticalStatus(1L, true);
        verify(mapper).syncPartyPoliticalStatus(1L, "中共党员（预备党员）");
        verify(mapper).syncPartyPoliticalStatus(1L, "中共党员");
        verify(mapper, never()).update(any());
    }

    @Test
    void missingOrDeletedStudentCausesSyncToFailSoCallerTransactionCannotSucceed() {
        assertThatThrownBy(() -> service.syncPartyPoliticalStatus(1L, true)).isInstanceOf(BusinessException.class);
        StuStudent deleted = new StuStudent(); deleted.setDeleted(1);
        when(mapper.findByIdAny(1L)).thenReturn(deleted);
        assertThatThrownBy(() -> service.syncPartyPoliticalStatus(1L, true)).isInstanceOf(BusinessException.class);
        verify(mapper, never()).syncPartyPoliticalStatus(anyLong(), anyString());
    }

    @Test
    void normalizedPoliticalStatusesHaveExactlyFourCanonicalValues() {
        for (String value : new String[]{"群众", "共青团员", "中共党员（预备党员）", "中共党员"}) {
            assertThat(StudentPoliticalStatus.normalize(" " + value + " ")).isEqualTo(value);
        }
        assertThat(StudentPoliticalStatus.normalize("中共预备党员")).isEqualTo("中共党员（预备党员）");
        assertThat(StudentPoliticalStatus.normalize("预备党员")).isEqualTo("中共党员（预备党员）");
        assertThat(StudentPoliticalStatus.normalize("中共党员(预备党员)")).isEqualTo("中共党员（预备党员）");
        assertThat(StudentPoliticalStatus.normalize(null)).isNull();
        assertThatThrownBy(() -> StudentPoliticalStatus.normalize("积极分子")).isInstanceOf(BusinessException.class);
    }

    private Configuration mapperConfig() throws Exception {
        Configuration cfg = new Configuration();
        cfg.getTypeAliasRegistry().registerAlias(StuStudent.class);
        cfg.getTypeAliasRegistry().registerAlias(com.kk.stumanager.modules.student.entity.StuProfileChange.class);
        for (String resource : new String[]{"mapper/student/StuStudentMapper.xml", "mapper/student/StuProfileChangeMapper.xml"}) {
            try (var input = new ClassPathResource(resource).getInputStream()) {
                new XMLMapperBuilder(input, cfg, resource, cfg.getSqlFragments()).parse();
            }
        }
        return cfg;
    }

    @Test
    void actualMapperInsertHasMatchingColumnsAndValuesForNewFields() throws Exception {
        var cfg = mapperConfig();
        var statement = cfg.getMappedStatement("com.kk.stumanager.modules.student.mapper.StuStudentMapper.insert");
        String sql = statement.getBoundSql(new StuStudent()).getSql().replaceAll("\\s+", " ");
        int open = sql.indexOf('('), end = sql.indexOf(')');
        int columns = sql.substring(open+1,end).split(",").length;
        String values = sql.substring(sql.indexOf("VALUES")+6);
        assertThat(values.split(",").length).isEqualTo(columns);
        assertThat(sql).contains("school_student_id", "candidate_source", "exam_type");
    }

    @Test
    void syncSqlPreservesExistingFullMemberAndDoesNotChangeOtherColumns() throws Exception {
        var cfg = mapperConfig();
        String sql = cfg.getMappedStatement("com.kk.stumanager.modules.student.mapper.StuStudentMapper.syncPartyPoliticalStatus")
                .getBoundSql(Map.of("id",1L,"politicalStatus","中共党员（预备党员）")).getSql();
        assertThat(sql).contains("WHEN political_status = '中共党员' THEN political_status", "deleted = 0")
                .doesNotContain("birth_date", "class_id", "phone =", "political_join_date");
    }

    @Test
    void staleProfileEditsAndPendingApprovalsCannotDemoteSyncedPartyIdentity() throws Exception {
        var cfg = mapperConfig();
        StuStudent dto = new StuStudent(); dto.setPoliticalStatus("群众");
        String edit = cfg.getMappedStatement("com.kk.stumanager.modules.student.mapper.StuStudentMapper.update").getBoundSql(dto).getSql();
        String approve = cfg.getMappedStatement("com.kk.stumanager.modules.student.mapper.StuProfileChangeMapper.applyToStudent")
                .getBoundSql(Map.of()).getSql();
        for (String sql : new String[]{edit, approve}) {
            assertThat(sql).contains("WHEN political_status = '中共党员' THEN political_status", "中共党员（预备党员）");
        }
    }
}
