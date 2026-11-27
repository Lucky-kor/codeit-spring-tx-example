package com.codeit.codeitspringtxexample.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 회원 가입 트랜잭션이 커밋/롤백되었는지 확인할 대상 테이블입니다. */
@NoArgsConstructor // JPA가 엔티티 객체를 만들 때 사용할 기본 생성자.
@Getter
@Setter
@Entity(name = "MEMBERS") // DB의 members 테이블에 대응합니다.
public class Member {
    // IDENTITY는 DB가 키를 생성합니다. INSERT SQL이 보여도 커밋되기 전이면 롤백할 수 있습니다.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long memberId;

    // 다시 실습할 때는 새 이메일/전화번호를 사용해 보세요. 중복 제약 오류와 실습에서 의도한 실패를 구분할 수 있습니다.
    @Column(nullable = false, unique = true, updatable = false)
    private String email;

    // updateMember에서 변경 감지를 확인하는 필드.
    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 13, unique = true)
    private String phone;

    // 생성 시각은 객체를 생성할 때 초기화합니다. 이 예제에서는 날짜 자동 갱신 기능을 다루지 않습니다.
    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // 현재 코드에서는 자동으로 갱신하지 않는 단순 필드입니다.
    @Column
    private LocalDateTime modifiedAt = LocalDateTime.now();
}
