package com.codeit.codeitspringtxexample.member.example;

import com.codeit.codeitspringtxexample.member.entity.Member;
import com.codeit.codeitspringtxexample.member.entity.MemberStatus;
import com.codeit.codeitspringtxexample.member.repository.MemberRepository;
import com.codeit.codeitspringtxexample.member.repository.MemberStatusRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 1단계 비교 예제입니다. 서비스에 @Transactional이 없으면 어떻게 되는지 살펴보세요.
 * 이 예제는 코드를 읽으며 비교하는 용도로, 실습 API에 연결되어 있지 않습니다.
 * 두 가입 API는 member/service/MemberService를 사용합니다.
 * 저장소의 save 자체에는 트랜잭션이 있지만, 여러 save를 하나의 업무 단위로 묶지는 못합니다.
 */
@Service
@RequiredArgsConstructor
public class MemberServiceExample {
    private final MemberStatusRepository memberStatusRepository;
    private final MemberRepository memberRepository;

    public Member createMember(Member member) {
        // ① 서비스 트랜잭션이 없으므로 이 save의 저장소 트랜잭션만 시작/커밋됩니다.
        Member savedMember = memberRepository.save(member);

        // ② 상태 save도 별도로 커밋됩니다. 뒤에서 예외가 나도 이미 끝난 두 커밋은 취소되지 않습니다.
        this.createMemberStatus(member.getName());
        return savedMember; // 상태 생성의 의도적인 예외 때문에 실행되지 않습니다.
    }

    public Member updateMember(Long memberId, String name) {
        Member findMember = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalArgumentException("회원을 찾을 수 없습니다."));
        // 업무 트랜잭션이 없으면 setter만으로 DB 갱신을 보장할 수 없습니다.
        // 실제 변경 감지 실습은 @Transactional이 있는 MemberService.updateMember를 사용해 보세요.
        findMember.setName(name);
        return findMember;
    }

    public void createMemberStatus(String name) {
        MemberStatus memberStatus = new MemberStatus();
        memberStatus.setUserName(name);
        memberStatusRepository.save(memberStatus);
        // 이 예외는 이미 커밋이 끝난 회원/상태 저장을 되돌리지 못합니다.
        throw new IllegalStateException("서비스 트랜잭션이 없어 회원과 상태가 이미 저장되었습니다.");
    }
}
