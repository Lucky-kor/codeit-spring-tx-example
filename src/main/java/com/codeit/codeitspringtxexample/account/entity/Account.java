package com.codeit.codeitspringtxexample.account.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 이체 실습의 잔액 한 건입니다. 연관관계 없이 숫자 두 개만 비교하여 트랜잭션에 집중합니다. */
@Entity
@NoArgsConstructor
@Getter
@Setter
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // DB가 ID를 발급합니다. 롤백되어도 번호가 비어 있을 수 있습니다.
    private Long accountId;
    @Column(nullable = false) // 금액 단위는 원입니다. 실습에서는 정수 잔액만 사용합니다.
    private long balance;
}
