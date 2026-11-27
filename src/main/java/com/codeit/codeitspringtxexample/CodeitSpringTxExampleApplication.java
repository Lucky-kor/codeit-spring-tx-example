package com.codeit.codeitspringtxexample;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// 애플리케이션의 실행 시작점입니다. 하위 패키지의 Controller/Service/Repository를 스프링 빈으로 등록합니다.
@SpringBootApplication
public class CodeitSpringTxExampleApplication {

    public static void main(String[] args) {
        // @Transactional은 스프링이 만든 서비스 프록시를 통해 적용됩니다.
        SpringApplication.run(CodeitSpringTxExampleApplication.class, args);
    }

}
