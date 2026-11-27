package com.codeit.codeitspringtxexample.member.example;

/**
 * 2단계에서는 아래 그림을 통해 스프링이 만드는 트랜잭션 프록시의 역할을 살펴보세요.
 * 이 클래스는 코드를 읽으며 이해하기 위한 예제이며, 직접 실행하거나 빈으로 등록하지 않습니다.
 *
 * <pre>
 * 컨트롤러
 *   → MemberService 프록시: @Transactional을 읽고 트랜잭션 시작
 *       → 실제 MemberService의 메서드 실행
 *           → 정상 반환: 프록시가 커밋
 *           → RuntimeException/Error 전파: 프록시가 롤백 (기본 규칙)
 * </pre>
 *
 * checked exception은 기본적으로 롤백 대상이 아니며, rollbackFor/noRollbackFor로 규칙을 바꿀 수 있습니다.
 * 예외 응답 여부와 함께 각 메서드의 규칙과 DB 결과를 확인하여 커밋/롤백 여부를 판단해 보세요.
 *
 * <pre>
 * 실제 MemberService.createMemberWithSelfInvocation
 *   → this.createMemberStatus: 같은 객체 안의 호출이므로 프록시를 건너뜀
 *       → 메서드에 적힌 REQUIRES_NEW는 이 호출에 적용되지 않음
 * </pre>
 *
 * 실제 동작은 MemberController의 두 가입 API와 MemberService의 번호 주석을 따라가 보세요.
 */
public final class MemberServiceTransactionProxyExample {
    // 설명 전용 클래스이므로 객체를 만들지 않습니다. 실제 프록시는 스프링이 자동으로 만듭니다.
    private MemberServiceTransactionProxyExample() {
    }
}
