package com.codeit.codeitspringtxexample.isolation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 읽는 요청 A가 한 트랜잭션 안에서 두 번 조회하는 동안, 다른 요청 B가 데이터를 바꿉니다.
 * 실습 순서: reset → A의 읽기 시작 → 첫 조회 로그 확인 → B의 change → A의 응답 비교.
 * 두 요청을 차례로 끝낸 뒤 비교하면 서로 겹치지 않으므로 격리 수준을 관찰할 수 없습니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IsolationService {
    private final IsolationAccountRepository repository;

    /** 다른 실습을 모두 끝낸 뒤 호출해 주세요. 진행 중인 읽기/쓰기 요청과 겹치지 않게 해 주세요. */
    @Transactional
    public void reset() {
        repository.deleteAllInBatch();
        repository.save(new IsolationAccount(1L, 1000));
    }

    // Controller가 각각의 메서드를 외부에서 호출하므로 각 isolation 설정이 적용됩니다.
    // PostgreSQL에서는 READ_UNCOMMITTED를 요청해도 READ_COMMITTED처럼 동작합니다.
    @Transactional(isolation = Isolation.READ_UNCOMMITTED, readOnly = true)
    public Observation readUncommitted(int waitSeconds) {
        return observe("READ_UNCOMMITTED", waitSeconds);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, readOnly = true)
    public Observation readCommitted(int waitSeconds) {
        return observe("READ_COMMITTED", waitSeconds);
    }

    // PostgreSQL의 REPEATABLE_READ는 Non-repeatable Read와 Phantom Read 모두 방지합니다.
    // 표준에서 허용하는 현상과 특정 DB에서 실제로 발생하는 현상을 구분해 주세요.
    @Transactional(isolation = Isolation.REPEATABLE_READ, readOnly = true)
    public Observation repeatableRead(int waitSeconds) {
        return observe("REPEATABLE_READ", waitSeconds);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE, readOnly = true)
    public Observation serializable(int waitSeconds) {
        return observe("SERIALIZABLE", waitSeconds);
    }

    /** B 요청: 기존 행의 값 변경과 조건에 맞는 새 행 추가를 함께 커밋합니다. */
    @Transactional
    public void change() {
        IsolationAccount account = findFirstAccount();
        account.setBalance(2000);
        repository.save(new IsolationAccount(2L, 1000));
        // 메서드를 빠져나가면 변경 감지로 UPDATE하고, INSERT와 함께 커밋합니다.
    }

    /**
     * Dirty Read를 확인하기 위한 B 요청입니다. SQL을 먼저 실행하지만 커밋하지 않은 채 기다립니다.
     * 이 대기 중 A의 read-uncommitted를 실행해 주세요. PostgreSQL에서는 9,999원이 보이지 않습니다.
     */
    @Transactional
    public void dirtyWriter(int waitSeconds) {
        checkWaitSeconds(waitSeconds);
        IsolationAccount account = findFirstAccount();
        account.setBalance(9999);
        repository.flush(); // flush는 SQL 실행이며, 커밋은 아닙니다.
        log.info("[isolation] 미커밋 잔액 9999 저장. 지금 A에서 read-uncommitted를 호출하세요.");
        pause(waitSeconds);
        // 런타임 예외가 이 메서드의 프록시까지 전파되므로 9,999원 변경은 롤백됩니다.
        throw new IllegalStateException("격리 수준 실습: 미커밋 변경을 의도적으로 롤백합니다.");
    }

    private Observation observe(String level, int waitSeconds) {
        checkWaitSeconds(waitSeconds);
        // 1. A가 읽은 최초 값입니다. reset 후라면 잔액 1,000원, 조건 일치 계좌 1개입니다.
        Long firstBalance = repository.readBalance();
        if (firstBalance == null) {
            throw new IllegalStateException("먼저 POST /tx/isolation/reset을 호출하세요.");
        }
        long firstCount = repository.countEligibleAccounts();
        log.info("[isolation] {} 첫 조회 완료: balance={}, count={}. {}초 후 다시 조회합니다.",
                level, firstBalance, firstCount, waitSeconds);

        // 2. A의 트랜잭션은 유지됩니다. 기다리는 사이 별도 요청 B가 변경하고 커밋합니다.
        pause(waitSeconds);

        // 3. 같은 트랜잭션에서 같은 쿼리를 반복합니다. 두 값의 차이를 관찰해 보세요.
        long secondBalance = repository.readBalance();
        long secondCount = repository.countEligibleAccounts();
        return new Observation(level, firstBalance, secondBalance, firstCount, secondCount);
    }

    private IsolationAccount findFirstAccount() {
        return repository.findById(1L).orElseThrow(
                () -> new IllegalStateException("먼저 POST /tx/isolation/reset을 호출하세요."));
    }

    private void checkWaitSeconds(int waitSeconds) {
        if (waitSeconds < 1 || waitSeconds > 30) {
            throw new IllegalArgumentException("waitSeconds는 1~30초로 지정하세요.");
        }
    }

    private void pause(int waitSeconds) {
        try {
            Thread.sleep(waitSeconds * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("실습 대기가 중단되었습니다.", e);
        }
    }

    // first/secondBalance의 차이: Non-repeatable Read.
    // first/secondCount의 차이: Phantom Read. record는 이 다섯 값을 JSON으로 돌려주는 DTO입니다.
    public record Observation(String level, long firstBalance, long secondBalance,
                              long firstCount, long secondCount) {
    }
}
