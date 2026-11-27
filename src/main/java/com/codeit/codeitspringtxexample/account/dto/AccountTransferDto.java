package com.codeit.codeitspringtxexample.account.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 모든 이체 API가 같은 JSON을 사용합니다. 예: {"fromId":1,"toId":2,"amount":100}. */
@NoArgsConstructor
@Getter
@Setter
public class AccountTransferDto {
    private Long fromId; // 출금할 계좌의 accountId.
    private Long toId; // 입금할 계좌의 accountId.
    private Long amount; // 양수인 이체 금액(원).
}
