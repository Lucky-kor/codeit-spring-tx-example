package com.codeit.codeitspringtxexample;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// 개발용 PostgreSQL 데이터에 영향을 주지 않고 빈 구성과 테스트 DB 연결을 확인합니다.
@SpringBootTest
@ActiveProfiles("test")
class CodeitSpringTxExampleApplicationTests {

    @Test
    void contextLoads() {
        // 빈 등록이나 DB 설정 문제로 컨텍스트가 시작되지 않으면 이 테스트가 실패합니다.
    }

}
