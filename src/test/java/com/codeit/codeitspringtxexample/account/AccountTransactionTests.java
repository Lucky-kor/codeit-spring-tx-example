package com.codeit.codeitspringtxexample.account;

import com.codeit.codeitspringtxexample.account.entity.Account;
import com.codeit.codeitspringtxexample.account.repository.AccountRepository;
import com.codeit.codeitspringtxexample.account.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 각 테스트는 새 계좌로 시작합니다. 테스트 자체에는 @Transactional을 붙이지 않습니다.
 * 그래야 서비스 프록시의 실제 커밋/롤백이 끝난 뒤 별도 조회로 결과를 확인할 수 있습니다.
 */
@SpringBootTest
@ActiveProfiles("test")
class AccountTransactionTests {
    @Autowired
    private AccountService accountService;
    @Autowired
    private AccountRepository accountRepository;

    private Long fromId;
    private Long toId;

    @BeforeEach
    void prepareTwoAccounts() {
        accountRepository.deleteAll();
        Account from = new Account();
        from.setBalance(1000);
        Account to = new Account();
        to.setBalance(1000);
        fromId = accountService.createPracticeAccount(from).getAccountId();
        toId = accountService.createPracticeAccount(to).getAccountId();
    }

    @Test
    void successfulTransferCommitsBothBalances() {
        accountService.transferSuccessfully(fromId, toId, 100);
        assertBalances(900, 1100);
    }

    @Test
    void runtimeExceptionRollsBackBothBalancesIncludingSelfInvokedSaves() {
        // saveAccount의 NOT_SUPPORTED가 내부 호출에서는 무시되므로 두 저장도 함께 롤백됩니다.
        assertThrows(RuntimeException.class,
                () -> accountService.transferWithRuntimeFailure(fromId, toId, 100));
        assertBalances(1000, 1000);
    }

    @Test
    void checkedExceptionCommitsByDefault() {
        assertThrows(Exception.class,
                () -> accountService.transferWithCheckedFailure(fromId, toId, 100));
        assertBalances(900, 1100);
    }

    @Test
    void rollbackForMakesCheckedExceptionRollBack() {
        assertThrows(Exception.class,
                () -> accountService.transferWithCheckedRollback(fromId, toId, 100));
        assertBalances(1000, 1000);
    }

    @Test
    void specificNoRollbackRuleCommitsDespiteIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class,
                () -> accountService.transfer(fromId, toId, 100));
        assertBalances(900, 1100);
    }

    @Test
    void failingRequiresNewAccountCreationLeavesNoNewAccount() {
        Account account = new Account();
        account.setBalance(1000);
        assertThrows(IllegalArgumentException.class, () -> accountService.createAccount(account));
        assertEquals(2, accountRepository.count());
    }

    private void assertBalances(long fromBalance, long toBalance) {
        assertEquals(fromBalance, accountService.getAccount(fromId).getBalance());
        assertEquals(toBalance, accountService.getAccount(toId).getBalance());
    }
}
