package com.codeit.codeitspringtxexample.member.controller;

import com.codeit.codeitspringtxexample.member.entity.Member;
import com.codeit.codeitspringtxexample.member.entity.MemberStatus;
import com.codeit.codeitspringtxexample.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 두 가입 API를 각각 호출한 뒤 GET API로 DB에 남은 결과를 비교해 보세요. */
@RestController
@RequestMapping("/tx/members")
@RequiredArgsConstructor
public class MemberController {
    private final MemberService memberService;

    /** 기존 주소도 사용할 수 있습니다. 계좌만 롤백되고 회원은 저장되어 HTTP 200을 반환합니다. */
    @PostMapping({"", "/requires-new"})
    public ResponseEntity<Member> postMember(@RequestBody Member member) {
        Member createdMember = memberService.createMember(member);
        return ResponseEntity.ok(createdMember);
    }

    /** 실패하도록 작성한 실습 API입니다. HTTP 500 이후 회원과 상태가 모두 롤백되었는지 확인해 보세요. */
    @PostMapping("/self-invocation")
    public ResponseEntity<Member> postMemberWithSelfInvocation(@RequestBody Member member) {
        return ResponseEntity.ok(memberService.createMemberWithSelfInvocation(member));
    }

    /** 가입 결과를 조회합니다. 실패 전후의 목록 차이로 커밋/롤백 여부를 확인해 보세요. */
    @GetMapping
    public List<Member> getMembers() {
        return memberService.getMembers();
    }

    /** MemberStatus는 교안의 UserStatus에 해당합니다. */
    @GetMapping("/statuses")
    public List<MemberStatus> getMemberStatuses() {
        return memberService.getMemberStatuses();
    }

    /** 저장된 회원의 이름을 바꾸며 트랜잭션 안에서의 변경 감지를 확인해 보세요. */
    @PatchMapping("/{member-id}")
    public ResponseEntity<Member> updateMember(@PathVariable("member-id") Long memberId,
                                              @RequestBody Member dto) {
        Member updatedMember = memberService.updateMember(memberId, dto.getName());
        return ResponseEntity.ok(updatedMember);
    }
}
