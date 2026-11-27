package com.codeit.codeitspringtxexample.account.repository;

import com.codeit.codeitspringtxexample.account.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 계좌의 저장/조회 기능을 스프링 데이터 JPA가 구현합니다.
 * 서비스에 트랜잭션이 있으면 기본 save는 그 트랜잭션에 참여하므로 즉시 별도 커밋되지 않습니다.
 */
public interface AccountRepository extends JpaRepository<Account, Long> {
}
