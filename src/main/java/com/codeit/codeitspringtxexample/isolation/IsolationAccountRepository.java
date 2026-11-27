package com.codeit.codeitspringtxexample.isolation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** DB에 매번 조회 SQL을 보내서 격리 수준을 관찰하기 위한 저장소입니다. */
public interface IsolationAccountRepository extends JpaRepository<IsolationAccount, Long> {
    // 엔티티 대신 숫자를 조회합니다. 같은 엔티티를 재조회할 때 JPA 1차 캐시의 값을
    // 돌려받아 DB의 격리 수준과 혼동하는 일을 피하기 위한 장치입니다.
    @Query("select a.balance from IsolationAccount a where a.id = 1")
    Long readBalance();

    // 같은 조건으로 다시 조회했을 때 새 행이 나타나는지(Phantom Read) 확인합니다.
    @Query("select count(a) from IsolationAccount a where a.balance >= 1000")
    long countEligibleAccounts();
}
