package com.codeit.codeitspringtxexample.account.service;

import com.codeit.codeitspringtxexample.account.entity.Account;
import com.codeit.codeitspringtxexample.account.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 읽는 순서: createPracticeAccount → transferSuccessfully → 나머지 transfer 메서드.
 * 모든 이체는 같은 잔액 변경을 실행합니다. 달라지는 것은 예외 종류와 롤백 규칙뿐입니다.
 * 컨트롤러가 이 빈의 public 메서드를 호출할 때 스프링 프록시가 트랜잭션을 적용합니다.
 */
@Service
@RequiredArgsConstructor
@Transactional // 메서드에 별도 설정이 없으면 REQUIRED: 기존 트랜잭션 참여, 없으면 시작.
public class AccountService {
    private final AccountRepository accountRepository;

    /** 이체 실습용 계좌를 준비합니다. 성공적으로 반환한 뒤 프록시가 커밋하므로 조회할 수 있습니다. */
    public Account createPracticeAccount(Account account) {
        // 새 계좌의 ID는 DB가 부여합니다. 요청 JSON에는 balance만 넣어 주세요.
        account.setAccountId(null);
        return accountRepository.save(account);
    }

    /** 기준 시나리오: 출금과 입금이 하나의 트랜잭션으로 함께 커밋됩니다. */
    public void transferSuccessfully(Long fromId, Long toId, long amount) {
        moveBalance(fromId, toId, amount);
    }

    /** 기본 규칙 1: RuntimeException이 프록시 밖으로 전달되면 출금/입금 모두 롤백됩니다. */
    public void transferWithRuntimeFailure(Long fromId, Long toId, long amount) {
        moveBalance(fromId, toId, amount);
        throw new RuntimeException("실습: 런타임 예외로 출금과 입금을 모두 롤백합니다.");
    }

    /** 기본 규칙 2: checked Exception은 기본 설정에서 롤백 대상이 아니므로 커밋됩니다. */
    public void transferWithCheckedFailure(Long fromId, Long toId, long amount) throws Exception {
        moveBalance(fromId, toId, amount);
        throw new Exception("실습: checked 예외이므로 기본 설정에서는 이체가 커밋됩니다.");
    }

    /** rollbackFor를 지정하면 checked Exception도 롤백할 수 있습니다. */
    @Transactional(rollbackFor = Exception.class)
    public void transferWithCheckedRollback(Long fromId, Long toId, long amount) throws Exception {
        moveBalance(fromId, toId, amount);
        throw new Exception("실습: rollbackFor 설정으로 checked 예외도 롤백합니다.");
    }

    /**
     * 기존 수업의 transfer는 IllegalArgumentException인데도 이체가 커밋되는 예제입니다.
     * rollbackFor=Exception보다 구체적인 noRollbackFor=IllegalArgumentException 규칙이 적용됩니다.
     * HTTP 오류 응답을 받았다고 DB가 반드시 롤백된 것은 아닙니다. 잔액을 꼭 다시 조회해 보세요.
     */
    @Transactional(rollbackFor = Exception.class,
            noRollbackFor = {IllegalArgumentException.class, ArrayIndexOutOfBoundsException.class})
    public void transfer(Long fromId, Long toId, long amount) throws Exception {
        moveBalance(fromId, toId, amount);
        throw new IllegalArgumentException("실습: noRollbackFor 설정으로 이체가 커밋됩니다.");
    }

    /**
     * 공통 실행 순서: ① 두 계좌 조회 → ② 출금 → ③ 입금.
     * 이 메서드는 별도 트랜잭션을 만들지 않고 호출한 public 메서드의 트랜잭션에서 실행됩니다.
     */
    private void moveBalance(Long fromId, Long toId, long amount) {
        if (amount <= 0 || fromId.equals(toId)) {
            throw new IllegalArgumentException("금액은 양수이고 두 계좌는 서로 달라야 합니다.");
        }
        Account from = accountRepository.findById(fromId).orElseThrow();
        Account to = accountRepository.findById(toId).orElseThrow();
        if (from.getBalance() < amount) {
            throw new RuntimeException("잔액이 부족합니다.");
        }

        from.setBalance(from.getBalance() - amount);
        this.saveAccount(from);
        to.setBalance(to.getBalance() + amount);
        this.saveAccount(to);
        // 조회한 엔티티는 현재 트랜잭션이 관리하므로 save 없이도 변경 감지로 반영할 수 있습니다.
        // 여기서는 기존 수업의 saveAccount 내부 호출을 관찰할 수 있도록 명시적으로 남겨 두었습니다.
        // SQL이 먼저 실행되었더라도 커밋 전이면 롤백할 수 있습니다. SQL 실행과 커밋은 다릅니다.
    }

    /**
     * 주의: 위 this.saveAccount(...)는 Self-Invocation이므로 NOT_SUPPORTED가 적용되지 않습니다.
     * 따라서 이체의 트랜잭션에 그대로 참여합니다. 이 어노테이션만 보고 별도로 커밋된다고 판단하지 않도록 주의해 주세요.
     * 다른 빈이 프록시를 통해 이 메서드를 호출했을 때만 NOT_SUPPORTED가 적용되어
     * 서비스 트랜잭션은 중단됩니다. 그때도 repository.save 자체의 트랜잭션은 별도로 동작합니다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void saveAccount(Account account) {
        accountRepository.save(account);
    }

    /**
     * 회원 가입에서 호출하는 의도적 실패 예제입니다. 일반 계좌 준비에는 createPracticeAccount를 사용해 주세요.
     * ① 회원 트랜잭션 잠시 중단 → ② 새 계좌 트랜잭션 시작 → ③ 계좌 저장 → ④ 예외로 계좌 롤백.
     * MemberService가 예외를 잡으면 회원 트랜잭션은 재개되어 정상 커밋할 수 있습니다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Account createAccount(Account account) {
        accountRepository.save(account);
        throw new IllegalArgumentException("실습: 회원은 유지하고 새 계좌만 롤백합니다.");
    }

    /** readOnly는 조회 의도를 알리는 설정입니다. 모든 DB에서 쓰기를 차단하는 보안 장치는 아닙니다. */
    @Transactional(readOnly = true)
    public Account getAccount(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("계좌를 찾을 수 없습니다."));
    }

    /** 예외가 발생한 요청 뒤 새 트랜잭션으로 실제 잔액과 계좌 수를 확인합니다. */
    @Transactional(readOnly = true)
    public List<Account> getAccounts() {
        return accountRepository.findAll();
    }
}
