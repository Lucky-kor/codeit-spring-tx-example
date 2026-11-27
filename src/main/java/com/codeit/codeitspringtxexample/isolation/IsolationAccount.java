package com.codeit.codeitspringtxexample.isolation;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 격리 수준을 비교하기 위한 작은 실습용 계좌입니다. 실제 회원/계좌 예제 데이터와 분리합니다.
 * 초기 상태: 1번 계좌의 잔액 1,000원, 잔액이 1,000원 이상인 계좌 수 1개.
 */
@Entity
@Table(name = "isolation_account")
@Getter
@Setter
@NoArgsConstructor
public class IsolationAccount {
    // 실습에서 항상 1번을 수정하고 2번을 추가하므로 ID를 직접 지정합니다.
    @Id
    private Long id;

    private long balance;

    public IsolationAccount(Long id, long balance) {
        this.id = id;
        this.balance = balance;
    }
}
