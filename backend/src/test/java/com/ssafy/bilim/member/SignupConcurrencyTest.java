package com.ssafy.bilim.member;

import com.ssafy.bilim.global.exception.GlobalExceptionHandler;
import com.ssafy.bilim.member.controller.MemberController;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.service.MemberService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

// 실행 방법과 결과: docs/test/SIGNUP_LOAD.md. 환경 변수는 RentalConcurrencyTest와 함께 쓴다.
@EnabledIfEnvironmentVariable(named = "RENTAL_RACE_DB_URL", matches = ".+")
class SignupConcurrencyTest {
    private static final int REQUESTS = 20;

    @EnableTransactionManagement
    static class Transactions {}

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private final String email = UUID.randomUUID() + "@example.invalid";
    private DriverManagerDataSource source;
    private JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        // 연결 풀이 없어 요청마다 DB 연결이 따로 열린다.
        source = new DriverManagerDataSource(System.getenv("RENTAL_RACE_DB_URL"),
                System.getenv("RENTAL_RACE_DB_USERNAME"), System.getenv("RENTAL_RACE_DB_PASSWORD"));
        var checked = new JdbcTemplate(source);
        String database = checked.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(database != null && database.matches(".+_race"),
                "테스트 전용 DB가 아닙니다: " + database);
        db = checked; // 확인을 통과한 DB에서만 close()가 정리한다.

        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setTypeAliasesPackage("com.ssafy.bilim.member.domain");
        factory.setMapperLocations(new ClassPathResource("mappers/MemberMapper.xml"));
        var session = new SqlSessionTemplate(factory.getObject());
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(source));
        context.registerBean(MemberMapper.class, () -> session.getMapper(MemberMapper.class));
        // 부딪히는 곳은 INSERT라 암호화 강도는 결과와 무관하다. 빨리 끝나게 가장 낮은 4를 쓴다.
        context.registerBean(PasswordEncoder.class, () -> new BCryptPasswordEncoder(4));
        context.register(Transactions.class, MemberService.class);
        context.refresh();
        mvc = MockMvcBuilders.standaloneSetup(new MemberController(context.getBean(MemberService.class)))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void close() {
        if (db != null) db.update("DELETE FROM members WHERE email=?", email);
        context.close();
    }

    @RepeatedTest(10)
    void onlyOneOfTwentySignupsWithSameEmailSucceeds() throws Exception {
        var responses = race();

        var created = responses.stream().filter(response -> response.getStatus() == 201).toList();
        assertEquals(1, created.size(), () -> "성공은 1건이어야 한다: " + describe(responses));
        assertEquals(REQUESTS - 1, responses.stream()
                        .filter(response -> response.getStatus() == 409 && body(response).contains("\"DUPLICATE_EMAIL\""))
                        .count(),
                () -> "나머지는 모두 409 DUPLICATE_EMAIL이어야 한다: " + describe(responses));
        // 저장된 회원이 한 명이 아니면 queryForObject가 예외를 던진다.
        long id = db.queryForObject("SELECT id FROM members WHERE email=?", Long.class, email);
        assertTrue(body(created.getFirst()).contains("\"id\":" + id + ","), "성공 응답은 저장된 회원이어야 한다");
    }

    private List<MockHttpServletResponse> race() throws Exception {
        List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(REQUESTS); var gate = source.getConnection()) {
            // 아직 없는 이메일의 자리를 잠근다. 중복 확인(SELECT)은 이 잠금을 기다리지 않으므로 모두 통과하고,
            // 모든 요청이 INSERT에서 멈춘다. DB 안에서 기다리는 것을 확인한 뒤 놓아준다.
            // 없는 행의 자리까지 잠그는 것은 REPEATABLE READ부터다.
            gate.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            gate.setAutoCommit(false);
            try (var lock = gate.prepareStatement("SELECT id FROM members WHERE email=? FOR UPDATE")) {
                lock.setString(1, email);
                assertFalse(lock.executeQuery().next());
                for (int i = 0; i < REQUESTS; i++) {
                    // 절반은 대문자와 공백을 섞는다. 저장할 때 같은 이메일로 정리되어야 한다.
                    String typed = i % 2 == 0 ? email : " " + email.toUpperCase() + " ";
                    futures.add(pool.submit(() -> signup(typed)));
                }
                awaitInsertWaits();
            } finally {
                gate.rollback();
            }
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (var future : futures) responses.add(future.get(15, TimeUnit.SECONDS));
            return responses;
        }
    }

    private MockHttpServletResponse signup(String typedEmail) throws Exception {
        return mvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"동시가입","email":"%s","password":"test-only-password"}
                """.formatted(typedEmail))).andReturn().getResponse();
    }

    private void awaitInsertWaits() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        int waiting;
        do {
            Thread.sleep(120); // INNODB_TRX는 0.1초 간격으로 갱신된다.
            waiting = db.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.innodb_trx t
                    JOIN performance_schema.threads p ON p.processlist_id=t.trx_mysql_thread_id
                    WHERE t.trx_state='LOCK WAIT' AND t.trx_query LIKE 'INSERT INTO members%'
                    AND p.processlist_db=DATABASE()
                    """, Integer.class);
        } while (waiting < REQUESTS && System.nanoTime() < deadline);
        assertEquals(REQUESTS, waiting, "동시에 INSERT에서 기다리는 요청 수");
    }

    private static String body(MockHttpServletResponse response) {
        return new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static List<String> describe(List<MockHttpServletResponse> responses) {
        return responses.stream().map(response -> response.getStatus() + " " + body(response)).toList();
    }
}
