package com.kk.stumanager.modules.award.service;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.mapper.AwardApplicationMapper;
import com.kk.stumanager.modules.award.mapper.AwardItemMapper;
import com.kk.stumanager.modules.award.mapper.AwardReviewMapper;
import com.kk.stumanager.modules.award.service.impl.AwardServiceImpl;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 显式 opt-in 的真实 MySQL/InnoDB 并发测试，默认不连接任何数据库。
 * AWARD_CONCURRENCY_JDBC_URL 必须指向隔离测试实例的含 test 字样的库。
 * 用户需 CREATE/DROP DATABASE 权限；测试只创建/删除独有的随机临时库。
 */
@EnabledIfEnvironmentVariable(named = "AWARD_CONCURRENCY_JDBC_URL", matches = ".+")
class AwardReviewQuotaMysqlTest {
    @Test
    void twoFinalReviewsWithOldRepeatableReadSnapshotsCannotExceedQuota() throws Exception {
        String url = System.getenv("AWARD_CONCURRENCY_JDBC_URL");
        assertThat(url).matches("jdbc:mysql://[^/]+/[A-Za-z0-9_]*test[A-Za-z0-9_]*(\\?.*)?");
        String user = System.getenv().getOrDefault("AWARD_CONCURRENCY_DB_USER", "root");
        String password = System.getenv().getOrDefault("AWARD_CONCURRENCY_DB_PASSWORD", "");
        String schema = "award_concurrency_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var bootstrap = DriverManager.getConnection(url, user, password);
             var ddl = bootstrap.createStatement()) {
            ddl.execute("CREATE DATABASE `" + schema + "`");
            try {
                String isolatedUrl = url.replaceFirst("/[^/?]+(?=\\?|$)", "/" + schema);
                var dataSource = new DriverManagerDataSource(isolatedUrl, user, password);
                var jdbc = new JdbcTemplate(dataSource);
                jdbc.execute("CREATE TABLE award_item (id BIGINT PRIMARY KEY, status INT, quota INT, deleted INT) ENGINE=InnoDB");
                jdbc.execute("CREATE TABLE edu_class (id BIGINT PRIMARY KEY, college_id BIGINT, deleted INT) ENGINE=InnoDB");
                jdbc.execute("CREATE TABLE stu_student (id BIGINT PRIMARY KEY, class_id BIGINT, deleted INT) ENGINE=InnoDB");
                jdbc.execute("CREATE TABLE award_application (id BIGINT PRIMARY KEY, item_id BIGINT, student_id BIGINT, "
                        + "apply_reason VARCHAR(100), status INT, review_remark VARCHAR(500), apply_time DATETIME, "
                        + "update_time DATETIME, deleted INT, INDEX quota_lookup(item_id, status, deleted)) ENGINE=InnoDB");
                jdbc.update("INSERT INTO award_item VALUES (1, 2, 1, 0)");
                jdbc.update("INSERT INTO edu_class VALUES (1, 1, 0)");
                jdbc.update("INSERT INTO stu_student VALUES (1, 1, 0), (2, 1, 0)");
                jdbc.update("INSERT INTO award_application (id,item_id,student_id,status,deleted) VALUES (1,1,1,1,0),(2,1,2,1,0)");

                var factoryBean = new SqlSessionFactoryBean();
                factoryBean.setDataSource(dataSource);
                Configuration config = new Configuration();
                config.setMapUnderscoreToCamelCase(true);
                factoryBean.setConfiguration(config);
                factoryBean.setMapperLocations(
                        new ClassPathResource("mapper/award/AwardItemMapper.xml"),
                        new ClassPathResource("mapper/award/AwardApplicationMapper.xml"));
                var sessions = new SqlSessionTemplate(factoryBean.getObject());
                var reviews = mock(AwardReviewMapper.class);
                var users = mock(SysUserService.class);
                when(users.findRoleCodes(99L)).thenReturn(List.of("admin"));
                var target = new AwardServiceImpl(sessions.getMapper(AwardItemMapper.class),
                        sessions.getMapper(AwardApplicationMapper.class), reviews,
                        mock(StuStudentService.class), mock(EduClassService.class), users,
                        mock(SysMessageService.class));
                var manager = new DataSourceTransactionManager(dataSource);
                ProxyFactory proxy = new ProxyFactory(target);
                proxy.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
                AwardService service = (AwardService) proxy.getProxy();
                var tx = new TransactionTemplate(manager);
                tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
                tx.setTimeout(15);
                var snapshotsReady = new CyclicBarrier(2);
                var pool = Executors.newFixedThreadPool(2);
                try {
                    var tasks = List.of(1L, 2L).stream().map(id -> pool.submit(() -> {
                        try (var auth = mockStatic(StpUtil.class)) {
                            auth.when(StpUtil::getLoginIdAsLong).thenReturn(99L);
                            auth.when(() -> StpUtil.hasPermission("award:review:level2")).thenReturn(true);
                            try {
                                return tx.execute(status -> {
                                    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM award_application WHERE status=2", Integer.class)).isZero();
                                    try { snapshotsReady.await(10, TimeUnit.SECONDS); }
                                    catch (Exception e) { throw new IllegalStateException(e); }
                                    AwardReviewCreate dto = new AwardReviewCreate();
                                    dto.setApplicationId(id); dto.setResult(1);
                                    service.review(dto);
                                    return true;
                                });
                            } catch (BusinessException e) {
                                assertThat(e.getMessage()).contains("名额已满");
                                return false;
                            }
                        }
                    })).toList();
                    int success = 0;
                    for (var task : tasks) if (Boolean.TRUE.equals(task.get(20, TimeUnit.SECONDS))) success++;
                    assertThat(success).isEqualTo(1);
                    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM award_application WHERE status=2", Integer.class)).isEqualTo(1);
                    verify(reviews, times(1)).insert(any());
                } finally {
                    pool.shutdownNow();
                    assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
                }
            } finally {
                // schema 由固定前缀 + UUID 生成，绝不删除 URL 中用户提供的库。
                ddl.execute("DROP DATABASE `" + schema + "`");
            }
        }
    }
}
