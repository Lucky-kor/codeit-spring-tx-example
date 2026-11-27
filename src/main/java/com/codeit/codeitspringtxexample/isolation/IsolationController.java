package com.codeit.codeitspringtxexample.isolation;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 두 터미널에서 A(조회)와 B(변경)를 각각 호출해 주세요. 순서는 examples/isolation/README.md를 참고해 주세요. */
@RestController
@RequestMapping("/tx/isolation")
@RequiredArgsConstructor
public class IsolationController {
    private final IsolationService service;

    // 실습 전 초기화합니다. 회원/계좌 API에서 만든 다른 데이터에는 영향을 주지 않습니다.
    @PostMapping("/reset")
    public ResponseEntity<Void> reset() {
        service.reset();
        return ResponseEntity.noContent().build();
    }

    // A: 조회 시작 후 로그의 "첫 조회 완료"를 보고 B를 실행해 주세요. 기본 대기는 10초입니다.
    @GetMapping("/read-uncommitted")
    public IsolationService.Observation readUncommitted(@RequestParam(defaultValue = "10") int waitSeconds) {
        return service.readUncommitted(waitSeconds);
    }

    @GetMapping("/read-committed")
    public IsolationService.Observation readCommitted(@RequestParam(defaultValue = "10") int waitSeconds) {
        return service.readCommitted(waitSeconds);
    }

    @GetMapping("/repeatable-read")
    public IsolationService.Observation repeatableRead(@RequestParam(defaultValue = "10") int waitSeconds) {
        return service.repeatableRead(waitSeconds);
    }

    @GetMapping("/serializable")
    public IsolationService.Observation serializable(@RequestParam(defaultValue = "10") int waitSeconds) {
        return service.serializable(waitSeconds);
    }

    // B: 기존 계좌 1,000→2,000원 + 새 계좌 1개 추가. 응답 204는 커밋이 끝났다는 뜻입니다.
    @PostMapping("/change")
    public ResponseEntity<Void> change() {
        service.change();
        return ResponseEntity.noContent().build();
    }

    // B: 먼저 시작해 미커밋 변경을 유지합니다. 마지막에 HTTP 500이 오는 것은 의도된 롤백입니다.
    @PostMapping("/dirty-writer")
    public void dirtyWriter(@RequestParam(defaultValue = "20") int waitSeconds) {
        service.dirtyWriter(waitSeconds);
    }
}
