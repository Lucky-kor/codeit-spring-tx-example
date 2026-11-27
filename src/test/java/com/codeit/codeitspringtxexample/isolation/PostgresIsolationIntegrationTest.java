package com.codeit.codeitspringtxexample.isolation;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 실제 PostgreSQL의 동시 트랜잭션 동작을 검증합니다. H2로 대체하면 이 테스트의 의미가 달라집니다.
 * RUN_POSTGRES_ISOLATION_TESTS=true와 postgres-test DB 설정을 제공했을 때만 실행합니다.
 * 테스트 자체에는 @Transactional을 붙이지 않습니다. 각 서비스 호출의 커밋/롤백을 관찰합니다.
 */
@SpringBootTest
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_ISOLATION_TESTS", matches = "true")
class PostgresIsolationIntegrationTest {
    @Autowired
    private IsolationService service;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void resetWithActualPostgres() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertEquals("PostgreSQL", connection.getMetaData().getDatabaseProductName(),
                    "이 테스트는 실제 PostgreSQL에서만 실행해야 합니다.");
        }
        service.reset();
    }

    @ParameterizedTest
    @ValueSource(strings = {"READ_UNCOMMITTED", "READ_COMMITTED", "REPEATABLE_READ", "SERIALIZABLE"})
    void comparesTheSameQueriesBeforeAndAfterAnotherTransactionCommits(String level) throws Exception {
        CountDownLatch firstReadFinished = new CountDownLatch(1);
        // "첫 조회 완료" 로그를 받은 뒤에만 B를 시작합니다. 로그를 신호로 사용해 실행 순서를 맞춥니다.
        try (LogSignal ignored = new LogSignal("첫 조회 완료", firstReadFinished)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                Future<IsolationService.Observation> requestA = executor.submit(() -> read(level, 5));
                assertTrue(firstReadFinished.await(10, TimeUnit.SECONDS), "A의 첫 조회가 완료되어야 합니다.");
                service.change(); // 별도 스레드인 A와 다른 트랜잭션입니다. 반환 시 커밋이 끝납니다.
                IsolationService.Observation result = requestA.get(15, TimeUnit.SECONDS);

                assertEquals(1000, result.firstBalance());
                assertEquals(1, result.firstCount());
                boolean seesNewCommit = level.equals("READ_UNCOMMITTED") || level.equals("READ_COMMITTED");
                assertEquals(seesNewCommit ? 2000 : 1000, result.secondBalance());
                assertEquals(seesNewCommit ? 2 : 1, result.secondCount());
            } finally {
                executor.shutdownNow();
            }
        }
    }

    @Test
    void readUncommittedStillDoesNotReadAnUncommittedUpdateInPostgres() throws Exception {
        CountDownLatch updateFlushed = new CountDownLatch(1);
        try (LogSignal ignored = new LogSignal("미커밋 잔액 9999 저장", updateFlushed)) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                Future<?> requestB = executor.submit(() -> service.dirtyWriter(5));
                assertTrue(updateFlushed.await(10, TimeUnit.SECONDS), "B의 미커밋 UPDATE가 실행되어야 합니다.");
                IsolationService.Observation result = service.readUncommitted(1);
                assertEquals(1000, result.firstBalance());
                assertEquals(1000, result.secondBalance());
                assertEquals(1, result.firstCount());
                assertEquals(1, result.secondCount());

                ExecutionException failure = assertThrows(ExecutionException.class,
                        () -> requestB.get(15, TimeUnit.SECONDS));
                assertInstanceOf(IllegalStateException.class, failure.getCause());
                assertEquals(1000, service.readCommitted(1).firstBalance(), "B가 롤백한 뒤에도 잔액은 1,000원입니다.");
            } finally {
                executor.shutdownNow();
            }
        }
    }

    private IsolationService.Observation read(String level, int waitSeconds) {
        return switch (level) {
            case "READ_UNCOMMITTED" -> service.readUncommitted(waitSeconds);
            case "READ_COMMITTED" -> service.readCommitted(waitSeconds);
            case "REPEATABLE_READ" -> service.repeatableRead(waitSeconds);
            case "SERIALIZABLE" -> service.serializable(waitSeconds);
            default -> throw new IllegalArgumentException(level);
        };
    }

    /** 테스트에서만 쓰는 실행 순서 신호입니다. 실습 서비스에는 테스트 전용 동기화 코드를 넣지 않습니다. */
    private static class LogSignal extends AppenderBase<ILoggingEvent> implements AutoCloseable {
        private final Logger logger = (Logger) LoggerFactory.getLogger(IsolationService.class);
        private final String marker;
        private final CountDownLatch signal;

        private LogSignal(String marker, CountDownLatch signal) {
            this.marker = marker;
            this.signal = signal;
            start();
            logger.addAppender(this);
        }

        @Override
        protected void append(ILoggingEvent event) {
            if (event.getFormattedMessage().contains(marker)) {
                signal.countDown();
            }
        }

        @Override
        public void close() {
            logger.detachAppender(this);
            stop();
        }
    }
}
