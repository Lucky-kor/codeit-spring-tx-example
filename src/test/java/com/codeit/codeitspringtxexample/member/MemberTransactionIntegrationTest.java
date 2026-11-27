package com.codeit.codeitspringtxexample.member;

import com.codeit.codeitspringtxexample.account.repository.AccountRepository;
import com.codeit.codeitspringtxexample.member.entity.Member;
import com.codeit.codeitspringtxexample.member.example.MemberServiceExample;
import com.codeit.codeitspringtxexample.member.repository.MemberRepository;
import com.codeit.codeitspringtxexample.member.repository.MemberStatusRepository;
import com.codeit.codeitspringtxexample.member.service.MemberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 테스트 자체에는 @Transactional을 붙이지 않습니다.
 * 서비스 프록시가 커밋/롤백을 끝낸 뒤 별도 저장소 조회로 실제 DB 결과를 검증하기 위해서입니다.
 */
@SpringBootTest
@ActiveProfiles("test")
class MemberTransactionIntegrationTest {
    @Autowired
    private MemberService memberService;
    @Autowired
    private MemberServiceExample memberServiceWithoutTransaction;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private MemberStatusRepository memberStatusRepository;
    @Autowired
    private AccountRepository accountRepository;

    @BeforeEach
    void clearSavedRows() {
        // 각 시나리오를 빈 테이블에서 시작합니다. ID가 1부터 다시 시작한다고 가정하지 않도록 주의해 주세요.
        memberStatusRepository.deleteAll();
        memberRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    @DisplayName("내부 호출의 REQUIRES_NEW가 무시되면 전파된 예외로 회원과 상태가 함께 롤백됩니다")
    void selfInvocationRollsBackMemberAndStatus() {
        assertThatThrownBy(() -> memberService.createMemberWithSelfInvocation(newMember()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Self-Invocation");

        assertThat(memberRepository.count()).isZero();
        assertThat(memberStatusRepository.count()).isZero();
        assertThat(accountRepository.count()).isZero();
    }

    @Test
    @DisplayName("외부 REQUIRES_NEW 계좌 실패를 처리하면 계좌만 롤백되고 회원은 커밋됩니다")
    void requiresNewRollsBackOnlyAccount() {
        Member savedMember = memberService.createMember(newMember());

        assertThat(memberRepository.findById(savedMember.getMemberId())).isPresent();
        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(accountRepository.count()).isZero();
        assertThat(memberStatusRepository.count()).isZero();
    }

    @Test
    @DisplayName("트랜잭션 안에서 조회한 회원은 save 재호출 없이 이름 변경이 반영됩니다")
    void dirtyCheckingCommitsNameChange() {
        Member savedMember = memberService.createMember(newMember());

        memberService.updateMember(savedMember.getMemberId(), "수정한 이름");

        assertThat(memberRepository.findById(savedMember.getMemberId()).orElseThrow().getName())
                .isEqualTo("수정한 이름");
    }

    @Test
    @DisplayName("서비스 트랜잭션이 없으면 저장소별 커밋 후 예외가 나도 회원과 상태가 남습니다")
    void noServiceTransactionLeavesBothCommitted() {
        assertThatThrownBy(() -> memberServiceWithoutTransaction.createMember(newMember()))
                .isInstanceOf(IllegalStateException.class);

        assertThat(memberRepository.count()).isEqualTo(1);
        assertThat(memberStatusRepository.count()).isEqualTo(1);
    }

    private Member newMember() {
        Member member = new Member();
        member.setName("트랜잭션 학습자");
        member.setEmail("student@example.com");
        member.setPhone("01012345678");
        return member;
    }
}
