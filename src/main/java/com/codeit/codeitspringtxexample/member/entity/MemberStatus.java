package com.codeit.codeitspringtxexample.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 가입 후 부가 정보를 저장하는 최소 엔티티입니다. 교안의 UserStatus에 해당합니다.
 * 회원과의 연관관계 없이 이름만 저장하여 트랜잭션 경계에 집중할 수 있도록 구성했습니다.
 */
@Entity
@NoArgsConstructor
@Getter
@Setter
public class MemberStatus {
    // 가입 실패 후 이 테이블에 행이 남는지 확인해 보세요. ID 번호의 연속 여부로 판단하지 않도록 주의해 주세요.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long memberStatusId;
    @Column(nullable = false) // 상태를 만든 회원의 이름을 기록합니다.
    private String userName;
}
