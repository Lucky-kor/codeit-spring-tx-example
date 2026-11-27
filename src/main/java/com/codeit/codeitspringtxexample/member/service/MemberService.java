package com.codeit.codeitspringtxexample.member.service;

import com.codeit.codeitspringtxexample.account.entity.Account;
import com.codeit.codeitspringtxexample.account.service.AccountService;
import com.codeit.codeitspringtxexample.member.entity.Member;
import com.codeit.codeitspringtxexample.member.entity.MemberStatus;
import com.codeit.codeitspringtxexample.member.repository.MemberRepository;
import com.codeit.codeitspringtxexample.member.repository.MemberStatusRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * createMemberWithSelfInvocation → createMember → updateMember 순서로 복습해 보세요.
 * 컨트롤러가 주입받은 이 서비스는 스프링 프록시이므로, 외부에서 public 메서드를 호출할 때
 * 프록시가 @Transactional 설정을 읽고 트랜잭션을 시작하고 끝냅니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {
    private final MemberStatusRepository memberStatusRepository;
    private final MemberRepository memberRepository;
    private final AccountService accountService;

    /**
     * 실습 1: 회원과 상태를 별도 트랜잭션으로 저장하려고 했지만, 실제로는 한 트랜잭션이 됩니다.
     * 예외 응답을 받은 뒤 회원과 상태가 모두 DB에 남지 않는지 확인해 보세요.
     */
    @Transactional
    public Member createMemberWithSelfInvocation(Member member) {
        // ① 컨트롤러 → MemberService 프록시: 회원 가입 트랜잭션 A를 시작합니다.
        memberRepository.save(member);

        // ② 같은 객체의 메서드 호출(Self-Invocation)은 프록시를 다시 통과하지 않습니다.
        // createMemberStatus의 REQUIRES_NEW가 적용되지 않아 상태 저장도 A에 참여합니다.
        // ③ 예외를 잡지 않고 외부 프록시까지 전달하므로 프록시는 A 전체를 롤백합니다.
        // 내부 호출 자체가 항상 전체 롤백을 일으키지는 않습니다. 여기서는 예외 전파가 원인입니다.
        this.createMemberStatus(member.getName());
        return member; // 의도적인 예외 때문에 이 줄은 실행되지 않습니다.
    }

    /**
     * 실습 2: 회원 가입과 실패하는 계좌 생성을 별도 트랜잭션으로 실행합니다.
     * 회원은 남고 계좌는 남지 않는지 확인해 보세요. 이 메서드는 상태를 만들지 않습니다.
     */
    @Transactional
    public Member createMember(Member member) {
        // ① 외부 프록시가 시작한 트랜잭션 A에서 회원을 저장합니다.
        Member savedMember = memberRepository.save(member);

        // ② 가입 축하금 1,000원을 가진 계좌를 만들어 봅니다. 계좌 서비스는 실습을 위해 실패하도록 작성되어 있습니다.
        Account account = new Account();
        account.setBalance(1000);
        try {
            // ③ 다른 빈의 프록시를 통과하므로 REQUIRES_NEW가 적용됩니다.
            // A를 잠시 보류하고 트랜잭션 B를 시작합니다. B에서 발생한 예외로 B가 먼저 롤백됩니다.
            accountService.createAccount(account);
        } catch (IllegalArgumentException e) {
            // ④ B가 롤백된 뒤 예외를 처리합니다. 정상 반환하는 A는 회원 저장을 커밋합니다.
            // 이 catch를 지우면 예외가 A의 프록시까지 전달되어 회원도 롤백됩니다.
            log.info("학습용 계좌 생성 실패를 처리했습니다. 회원 가입은 계속합니다: {}", e.getMessage());
        }
        return savedMember;
    }

    /** 조회한 영속 엔티티를 바꾸면 커밋 시 변경 감지로 UPDATE가 실행됩니다. */
    @Transactional
    public Member updateMember(Long memberId, String name) {
        // ① 같은 트랜잭션에서 조회한 객체는 영속성 컨텍스트가 관리합니다.
        Member findMember = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다."));
        // ② save를 다시 호출하지 않아도 변경 내용이 커밋 시 반영됩니다.
        findMember.setName(name);
        return findMember;
    }

    /**
     * 별도 트랜잭션을 선언했어도 this.createMemberStatus(...)에는 적용되지 않습니다.
     * 외부에서 이 빈의 프록시를 거쳐 호출해야 REQUIRES_NEW가 동작합니다.
     * 교안의 UserStatus는 이 프로젝트의 MemberStatus 엔티티에 해당합니다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createMemberStatus(String name) {
        MemberStatus memberStatus = new MemberStatus();
        memberStatus.setUserName(name);
        memberStatusRepository.save(memberStatus);
        // 상태를 저장한 뒤 실패하도록 작성했습니다. 어느 트랜잭션이 롤백되는지 확인해 보세요.
        throw new IllegalStateException("학습용 상태 생성 실패: Self-Invocation을 확인하세요.");
    }

    /** 회원이 실제로 커밋되었는지는 쓰기 요청이 끝난 뒤 별도 조회로 확인해 보세요. */
    @Transactional(readOnly = true)
    public List<Member> getMembers() {
        return memberRepository.findAll();
    }

    /** 실패한 상태 생성이 롤백되었다면 이 목록에 새 상태가 남지 않습니다. */
    @Transactional(readOnly = true)
    public List<MemberStatus> getMemberStatuses() {
        return memberStatusRepository.findAll();
    }
}
