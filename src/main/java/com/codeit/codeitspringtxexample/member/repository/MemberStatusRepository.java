package com.codeit.codeitspringtxexample.member.repository;

import com.codeit.codeitspringtxexample.member.entity.MemberStatus;
import org.springframework.data.jpa.repository.JpaRepository;

/** 상태 저장과 롤백 여부를 확인하는 조회에 사용합니다. DB 작업의 경계는 서비스에서 정합니다. */
public interface MemberStatusRepository extends JpaRepository<MemberStatus, Long> {
}
