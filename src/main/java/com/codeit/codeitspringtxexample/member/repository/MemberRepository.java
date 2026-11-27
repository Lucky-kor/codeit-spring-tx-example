package com.codeit.codeitspringtxexample.member.repository;

import com.codeit.codeitspringtxexample.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 회원 저장/조회에 사용하는 Spring Data JPA 저장소입니다.
 * 서비스 트랜잭션 안에서 save를 호출하면 해당 트랜잭션에 참여하며, save 호출만으로 커밋되지는 않습니다.
 */
public interface MemberRepository extends JpaRepository<Member, Long> {
}
