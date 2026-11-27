package com.codeit.codeitspringtxexample.account.controller;

import com.codeit.codeitspringtxexample.account.dto.AccountTransferDto;
import com.codeit.codeitspringtxexample.account.entity.Account;
import com.codeit.codeitspringtxexample.account.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ① 계좌 두 개 생성 → ② ID를 넣어 이체 API 호출 → ③ GET으로 잔액 재확인.
 * 실패 API의 HTTP 500은 실습에서 의도한 결과입니다. 커밋/롤백 여부는 잔액으로 구분해 보세요.
 * 컨트롤러에는 @Transactional을 붙이지 않아 서비스 프록시가 트랜잭션 경계를 맡습니다.
 */
@RestController
@RequestMapping("/v12/accounts")
@RequiredArgsConstructor
public class AccountController {
    private final AccountService accountService;

    /** 준비용 정상 생성 요청입니다. 예: {"balance":1000}. 응답의 accountId를 이체 요청에서 사용해 주세요. */
    @PostMapping
    public ResponseEntity<Account> createAccount(@RequestBody Account account) {
        return ResponseEntity.ok(accountService.createPracticeAccount(account));
    }

    /** 모든 계좌를 조회하여 이체 전후와 회원 가입 실패 시나리오를 확인합니다. */
    @GetMapping
    public ResponseEntity<List<Account>> getAccounts() {
        return ResponseEntity.ok(accountService.getAccounts());
    }

    @GetMapping("/{account-id}")
    public ResponseEntity<Account> getAccount(@PathVariable("account-id") Long accountId) {
        return ResponseEntity.ok(accountService.getAccount(accountId));
    }

    /** 정상 완료: 두 계좌의 변경이 함께 커밋됩니다. */
    @PostMapping("/transfer/success")
    public ResponseEntity<Void> transferSuccessfully(@RequestBody AccountTransferDto dto) {
        accountService.transferSuccessfully(dto.getFromId(), dto.getToId(), dto.getAmount());
        return ResponseEntity.ok().build();
    }

    /** RuntimeException 기본 규칙: HTTP 500을 반환하며, 두 잔액 모두 이체 전 값으로 롤백됩니다. */
    @PostMapping("/transfer/runtime-failure")
    public ResponseEntity<Void> transferWithRuntimeFailure(@RequestBody AccountTransferDto dto) {
        accountService.transferWithRuntimeFailure(dto.getFromId(), dto.getToId(), dto.getAmount());
        return ResponseEntity.ok().build();
    }

    /** checked 예외 기본 규칙: HTTP 500이어도 두 잔액은 변경되어 있습니다. */
    @PostMapping("/transfer/checked-failure")
    public ResponseEntity<Void> transferWithCheckedFailure(@RequestBody AccountTransferDto dto) throws Exception {
        accountService.transferWithCheckedFailure(dto.getFromId(), dto.getToId(), dto.getAmount());
        return ResponseEntity.ok().build();
    }

    /** checked 예외 + rollbackFor: HTTP 500을 반환하며, 두 잔액 모두 롤백됩니다. */
    @PostMapping("/transfer/checked-rollback")
    public ResponseEntity<Void> transferWithCheckedRollback(@RequestBody AccountTransferDto dto) throws Exception {
        accountService.transferWithCheckedRollback(dto.getFromId(), dto.getToId(), dto.getAmount());
        return ResponseEntity.ok().build();
    }

    /** 기존 /transfer도 유지합니다. noRollbackFor로 HTTP 500이어도 이체는 커밋됩니다. */
    @PostMapping({"/transfer", "/transfer/no-rollback"})
    public ResponseEntity<Void> transfer(@RequestBody AccountTransferDto dto) throws Exception {
        accountService.transfer(dto.getFromId(), dto.getToId(), dto.getAmount());
        return ResponseEntity.ok().build();
    }
}
