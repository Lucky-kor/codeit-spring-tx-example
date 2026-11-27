# Spring 트랜잭션 실습과 복습 가이드

이 프로젝트는 [수업 학습 자료](https://calm-individual-12a.notion.site/Spring-Transaction-41bc6b709828807583dbfbf7270bb3ff)와 함께 스프링 트랜잭션을 연습할 수 있도록 구성한 예제입니다. **실행 전에 결과를 예상하고, 요청을 보낸 뒤 DB에 실제로 남은 값을 확인하는 과정**을 연습해 보세요. 일부 API는 예외가 발생했을 때의 커밋과 롤백을 비교할 수 있도록 의도적으로 예외를 발생시킵니다.

이 자료에서는 트랜잭션 기본 개념과 ACID, 선언적 트랜잭션과 프록시, 전파, 격리 수준, 예외와 롤백, 트랜잭션 경계를 정할 때의 주의점을 학습합니다. 프로그래밍 방식 트랜잭션은 교안의 설명을 읽으며 개념을 확인해 주세요. 코드 실습은 `@Transactional`을 사용하는 선언적 트랜잭션을 중심으로 진행합니다.

## 1. 준비와 실행

### 필요한 환경

- JDK 17 이상. 컴파일은 `build.gradle`의 Java 17 toolchain을 사용하므로 JDK 17도 설치되어 있어야 합니다.
- PostgreSQL과 접속 가능한 **학습용 DB**. 별도 DB 없이 자동 테스트부터 해보려면 아래의 `./gradlew test`를 실행해 주세요.
- HTTP 요청을 보낼 터미널. 예시는 `curl`이며 Postman에서도 같은 메서드·URL·JSON을 사용할 수 있습니다.

기본 접속 설정은 `src/main/resources/application-dev.yml`에서 확인하실 수 있습니다.

| 항목 | 기본값 |
| --- | --- |
| DB URL | `jdbc:postgresql://localhost:5432/codeitpractice` |
| 사용자 | `admin` |
| 비밀번호 | `q1w2e3r4` |
| 실행 프로필 | `dev` |
| HTTP 포트 | `8080` |

기존 수업 DB가 있으시면 그대로 사용하셔도 됩니다. 새로 준비하시는 경우에는 PostgreSQL 관리자 세션에서 다음 명령을 실행해 주세요. 사용자나 DB가 이미 있다면 해당 생성 명령은 건너뛰어 주세요.

```sql
CREATE ROLE admin WITH LOGIN PASSWORD 'q1w2e3r4';
CREATE DATABASE codeitpractice OWNER admin;
```

프로젝트 루트에서 다음 명령으로 애플리케이션을 실행해 주세요.

```bash
./gradlew bootRun
```

접속 정보가 다른 경우에는 설정 파일을 수정하거나 다음과 같이 환경변수로 지정해 주세요.

```bash
DB_URL=jdbc:postgresql://localhost:5432/codeitpractice \
DB_USERNAME=admin DB_PASSWORD=q1w2e3r4 ./gradlew bootRun
```

**`ddl-auto: create` 설정에 따라 앱을 시작할 때 이 프로젝트의 테이블을 다시 생성하며, 기존 데이터는 삭제됩니다.** 따라서 학습용 DB에서 실행해 주세요. 앱을 재시작하면 실습 데이터도 초기화됩니다. 이메일·전화번호 중복 오류가 발생하면 새로운 값을 사용하시거나 앱을 재시작해 주세요.

서버 로그에서는 SQL과 트랜잭션의 시작·커밋·롤백을 확인할 수 있습니다. 서비스의 트랜잭션 경계를 관찰하기 쉽도록 `application.yml`에 `open-in-view: false`를 설정했습니다. 실습 데이터는 아래의 API를 호출하면서 직접 만들어 보겠습니다.

### 자동 테스트부터 실행하기

```bash
./gradlew test
```

회원·이체 테스트는 `test` 프로필의 메모리 H2를 사용하므로 개발용 PostgreSQL에 접속하지 않습니다. 실제 PostgreSQL을 사용하는 격리 수준 테스트는 기본 실행에서는 건너뜁니다. 해당 테스트의 실행 방법은 9절에서 안내합니다.

## 2. 어디서부터 읽고 따라 작성하면 좋을까요?

각 단계에서 **코드 읽기 → 호출 순서 그리기 → 결과 예상 → 실행 → 별도 GET으로 확인** 순서로 진행해 보세요. 프록시의 동작을 확인하려면 스프링이 주입한 서비스 빈을 호출해야 합니다. 서비스를 `new`로 직접 생성하면 이 프록시가 적용되지 않는다는 점을 함께 기억해 주세요.

| 순서 | 먼저 볼 파일·메서드 | 확인할 질문 | 실행할 부분 |
| --- | --- | --- | --- |
| 1 | `account/entity/Account`, `account/dto/AccountTransferDto`, 각 Repository | 무엇을 저장하고 조회하나요? | 4절 계좌 두 개 준비 |
| 2 | `member/example/MemberServiceExample` | 업무 트랜잭션이 없으면 여러 save가 함께 취소되나요? | 읽기와 `MemberTransactionIntegrationTest`의 비교 테스트 |
| 3 | `member/example/MemberServiceTransactionProxyExample` | 실제 메서드 실행 전후에 프록시가 어떤 역할을 하나요? | 설명용 흐름도 읽기 |
| 4 | `AccountService.transferSuccessfully`, `moveBalance` | 출금과 입금을 왜 한 트랜잭션으로 묶어야 하나요? | 4절 정상 이체 |
| 5 | `AccountService`의 다른 transfer 메서드 | 예외 종류·규칙에 따라 결과가 어떻게 달라지나요? | 5절 롤백 비교 |
| 6 | `MemberController`, `MemberService`의 두 가입 메서드 | 내부 호출과 다른 빈 호출에서 프록시를 통과하나요? | 6절 핵심 가입 비교 |
| 7 | `MemberService.updateMember`, `AccountService.getAccount` | 변경 감지와 readOnly는 무엇을 뜻하나요? | 7절 이름 변경 |
| 8 | `isolation/IsolationService`, `IsolationAccountRepository` | 동시에 커밋된 변경이 같은 트랜잭션에 보이나요? | 8절과 별도 격리 수준 가이드 |

Java 파일은 모두 `src/main/java/com/codeit/codeitspringtxexample/` 아래에 있습니다. `CodeitSpringTxExampleApplication`은 실행 시작점이며, Controller는 HTTP 진입점, Service는 업무 트랜잭션의 경계, Repository는 DB 접근을 담당합니다. 엔티티의 주석에서는 저장 대상과 실습에서 관찰할 필드를 확인하실 수 있습니다.

직접 따라 작성하실 때는 엔티티와 저장소부터 준비해 주세요. 정상적으로 동작하는 서비스와 컨트롤러를 연결한 뒤, 실패 시나리오를 하나씩 추가해 보시면 흐름을 이해하기 쉽습니다. 이체 예제에서는 잔액을 바꾸는 `moveBalance`를 공통으로 사용하면서 예외와 어노테이션의 차이를 비교합니다. 각 시나리오를 별도 API로 준비했으므로 구현을 수정하지 않고도 결과를 비교하실 수 있습니다.

## 3. 실행 전에 알아둘 기본 개념

트랜잭션은 여러 DB 작업을 하나의 처리 단위로 묶습니다. 이체를 예로 들면, 출금과 입금이 모두 반영되거나 모두 취소되어야 합니다.

| ACID | 이 예제에서 생각할 내용 |
| --- | --- |
| 원자성 Atomicity | 이체의 두 잔액 변경이 함께 커밋되거나 롤백되나요? |
| 일관성 Consistency | 정상 이체 후 두 계좌의 합계가 유지되나요? 잔액 부족 같은 업무 조건을 코드에서 확인하나요? |
| 격리성 Isolation | 다른 요청이 바꾼 값을 언제 읽을 수 있나요? |
| 지속성 Durability | 커밋이 끝난 결과를 이후 요청에서도 조회할 수 있나요? |

현재 학습 설정에서는 재시작할 때 테이블을 초기화하므로, 지속성을 확인하기 위해 앱을 재시작하면 데이터가 사라집니다. 이 설정의 목적이 실습 초기화라는 점을 기억해 주세요. 또한 잘못된 이체 금액과 같은 업무 규칙은 트랜잭션 어노테이션이 자동으로 판단해 주지 않으므로 코드에서 확인해야 합니다.

일반적인 선언적 트랜잭션의 흐름을 다음과 같이 살펴보겠습니다.

![선언적 트랜잭션의 기본 흐름](docs/diagrams/transaction-proxy-flow.png)

[기본 흐름 이미지 크게 보기](docs/diagrams/transaction-proxy-flow.png)

그림과 함께 다음 순서로 따라가 보세요. 아래 흐름은 외부 요청이 새로운 트랜잭션을 시작하는 경우입니다.

| 순서 | 실행 위치 | 확인할 내용 |
| --- | --- | --- |
| 1 | Controller | 스프링이 주입한 서비스 빈을 호출합니다. |
| 2 | Service 프록시 | `@Transactional` 설정을 읽고 트랜잭션을 시작합니다. |
| 3 | 실제 Service → Repository → DB | 같은 트랜잭션에서 업무 로직과 DB 작업을 실행합니다. |
| 4 | Service 프록시 | 정상 반환이면 커밋하고, 롤백 대상 예외가 전달되면 롤백합니다. |
| 5 | Controller | 트랜잭션 처리가 끝난 뒤 결과 또는 예외를 전달받습니다. |

이미 진행 중인 트랜잭션에 참여하는 경우에는 참여한 메서드가 끝날 때마다 커밋되는 것이 아닙니다. 바깥 트랜잭션이 끝나는 경계도 함께 확인해 주세요.

`save()`를 호출했다고 해서 트랜잭션 전체가 커밋된 것은 아닙니다. INSERT/UPDATE SQL이 보이더라도 커밋 전이라면 롤백할 수 있습니다. 예외 응답을 받았을 때도 롤백 여부를 따로 확인해야 합니다. 실습에서는 **메서드의 롤백 규칙과 요청 후 DB 값**을 함께 살펴봐 주세요.

## 4. 기준 실습: 계좌 준비와 정상 이체

먼저 다음 요청으로 계좌 두 개를 만들어 주세요. 각 응답에 포함된 `accountId`는 이후 이체 요청에 사용하므로 메모해 주세요.

```bash
curl -i -X POST http://localhost:8080/v12/accounts \
  -H 'Content-Type: application/json' -d '{"balance":1000}'

curl -i -X POST http://localhost:8080/v12/accounts \
  -H 'Content-Type: application/json' -d '{"balance":1000}'

curl http://localhost:8080/v12/accounts
```

이후 예시의 `1`, `2`는 **방금 응답받은 실제 ID로 바꾸어 주세요.** 롤백이 발생해도 이미 발급된 ID 번호는 되돌아가지 않을 수 있습니다. 따라서 ID 번호의 빈자리보다는 실제 데이터가 남아 있는지 확인해 주세요.

```bash
curl -i -X POST http://localhost:8080/v12/accounts/transfer/success \
  -H 'Content-Type: application/json' \
  -d '{"fromId":1,"toId":2,"amount":100}'

curl http://localhost:8080/v12/accounts
```

예상 결과: HTTP `200`, 출금 계좌 `900`, 입금 계좌 `1100`, 합계 `2000`.

`AccountController.transferSuccessfully` → `AccountService.transferSuccessfully` → `moveBalance` 순서로 코드를 따라가 보세요. 클래스에 선언한 `@Transactional`이 정상 이체에도 적용되며, 두 계좌를 조회한 뒤 출금과 입금을 같은 트랜잭션에서 처리합니다.

## 5. 예외가 발생하면 항상 롤백될까요?

**각 시나리오를 시작할 때마다 잔액이 각각 1,000원인 새 계좌 두 개를 만들고, 그 ID를 사용해 주세요.** 기존 계좌를 계속 사용하면 앞서 커밋된 이체 때문에 기준 잔액이 달라질 수 있습니다. 비교를 위해 이체 금액은 `100`으로, 두 ID는 서로 다른 계좌로 지정해 주세요.

| 이체 경로(`/v12/accounts` 다음) | 서비스 메서드 | HTTP | 출금/입금 잔액 | 이유 |
| --- | --- | --- | --- | --- |
| `/transfer/success` | `transferSuccessfully` | 200 | 900 / 1100 | 정상 반환, 커밋 |
| `/transfer/runtime-failure` | `transferWithRuntimeFailure` | 500 | 1000 / 1000 | 기본 RuntimeException 롤백 |
| `/transfer/checked-failure` | `transferWithCheckedFailure` | 500 | 900 / 1100 | checked 예외는 기본 규칙에서 커밋 |
| `/transfer/checked-rollback` | `transferWithCheckedRollback` | 500 | 1000 / 1000 | `rollbackFor = Exception.class` |
| `/transfer/no-rollback` | `transfer` | 500 | 900 / 1100 | 구체적인 `noRollbackFor` 규칙 적용 |

먼저 다음 요청으로 런타임 예외에 따른 롤백을 확인해 보세요. 이후에는 표의 다른 경로도 같은 형식의 JSON으로 호출해 보시면 됩니다.

```bash
curl -i -X POST http://localhost:8080/v12/accounts/transfer/runtime-failure \
  -H 'Content-Type: application/json' \
  -d '{"fromId":1,"toId":2,"amount":100}'

curl http://localhost:8080/v12/accounts
```

이 실습에서 HTTP `500`과 서버의 예외 로그는 의도한 결과입니다. `noRollbackFor` 실습에서는 `IllegalArgumentException`이 발생해도 이체가 커밋됩니다. HTTP 응답과 조회한 잔액을 함께 비교해 보세요. 기존 `/v12/accounts/transfer` 주소로도 같은 메서드를 호출하실 수 있습니다.

기본 규칙에서는 `RuntimeException`과 `Error`가 발생하면 롤백하고, checked 예외가 발생하면 커밋합니다. `rollbackFor`와 `noRollbackFor`가 함께 있으면 발생한 예외에 더 구체적으로 일치하는 규칙을 따릅니다. 이 설명은 현재 프로젝트 설정을 기준으로 합니다. 자세한 규칙이 궁금하시면 [Spring @Transactional 문서](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)를 참고해 주세요.

`moveBalance` 안의 `this.saveAccount()`도 살펴봐 주세요. `saveAccount`에는 `NOT_SUPPORTED`가 선언되어 있지만, **내부 호출이므로 해당 설정은 적용되지 않습니다.** 현재 이체 트랜잭션 안에서 실행되기 때문에 런타임 예외가 발생하면 두 변경이 함께 롤백됩니다. 메서드 호출은 정상적으로 이루어지지만, 그 호출 지점에서 별도의 트랜잭션 설정이 적용되지는 않는다는 점을 구분해 주세요.

## 6. 핵심 실습: Self-Invocation과 REQUIRES_NEW 비교

교안의 UserStatus에 해당하는 엔티티는 이 프로젝트에서 `MemberStatus`라는 이름을 사용합니다. 두 시나리오를 비교하기 쉽도록 각각 별도의 API로 구성했습니다. 상태 생성과 계좌 생성은 **저장 직후 의도적으로 예외가 발생**하도록 준비되어 있습니다.

실습 전후에 다음 세 목록을 비교해 주세요. 이미 데이터가 있다면 전체 목록이 비어 있는지보다는 이번 요청으로 만든 데이터가 추가되었는지 살펴보시면 됩니다.

```bash
curl http://localhost:8080/tx/members
curl http://localhost:8080/tx/members/statuses
curl http://localhost:8080/v12/accounts
```

### A. 내부 호출: 회원과 상태가 모두 롤백

먼저 상태 생성이 실패해도 회원 가입은 유지하려는 상황을 생각해 보겠습니다. 내부 호출로 인해 `REQUIRES_NEW`가 적용되지 않고 예외도 외부 프록시까지 전달되면, 실제로는 회원과 상태가 모두 롤백됩니다.

```bash
curl -i -X POST http://localhost:8080/tx/members/self-invocation \
  -H 'Content-Type: application/json' \
  -d '{"email":"self01@example.com","name":"내부호출 학습자","phone":"01011110001"}'
```

예상 결과는 HTTP `500`이며, 이번에 생성하려던 회원과 상태는 모두 조회 목록에 추가되지 않습니다. 이 API에서는 계좌 생성은 수행하지 않습니다.

![내부 호출에서 회원과 상태가 함께 롤백되는 흐름](docs/diagrams/self-invocation-rollback.png)

[내부 호출 이미지 크게 보기](docs/diagrams/self-invocation-rollback.png)

| 순서 | 실행 위치 | 확인할 내용 |
| --- | --- | --- |
| 1 | MemberService 프록시 | 회원 가입 트랜잭션 A를 시작합니다. |
| 2 | 실제 MemberService | A에서 회원을 저장합니다. |
| 3 | `this.createMemberStatus(...)` | 프록시를 다시 거치지 않으므로 `REQUIRES_NEW`가 적용되지 않습니다. |
| 4 | 실제 MemberService | 상태도 A에서 저장한 뒤 `IllegalStateException`이 발생합니다. |
| 5 | MemberService 프록시 | 예외가 이 프록시까지 전달되어 A 전체를 롤백합니다. |
| 6 | Controller | HTTP `500`을 반환하며, 이번 회원과 상태는 모두 남지 않습니다. |

`MemberService.createMemberWithSelfInvocation` → `createMemberStatus` 순서로 코드를 따라가 보세요. 같은 객체 안에서 이루어지는 `this` 호출은 프록시를 다시 거치지 않습니다. **전체가 롤백되는 이유는 내부 호출에 더해, 같은 트랜잭션에서 발생한 롤백 대상 예외가 외부 프록시까지 전달되기 때문**입니다.

`REQUIRES_NEW`를 적용하더라도 회원 저장을 유지하려면 예외가 어디까지 전달되는지 함께 확인해야 합니다. 별도 트랜잭션에서 발생한 예외가 외부 프록시까지 전달되면 외부 트랜잭션도 롤백될 수 있습니다. 다음 B에서는 별도 빈 호출과 외부의 예외 처리를 함께 살펴보겠습니다.

### B. 별도 빈 호출: 계좌만 롤백, 회원은 커밋

```bash
curl -i -X POST http://localhost:8080/tx/members/requires-new \
  -H 'Content-Type: application/json' \
  -d '{"email":"new01@example.com","name":"별도트랜잭션 학습자","phone":"01011110002"}'
```

예상 결과는 HTTP `200`이며, 응답에는 회원 ID가 포함됩니다. 회원 목록에는 새 회원이 추가되지만 계좌 목록에는 새 계좌가 추가되지 않습니다. 이 API에서는 상태 생성은 수행하지 않습니다. 기존 `POST /tx/members`로도 같은 시나리오를 실행하실 수 있습니다.

![별도 계좌 트랜잭션을 롤백하고 회원 트랜잭션을 커밋하는 흐름](docs/diagrams/requires-new-account-rollback.png)

[별도 빈 호출 이미지 크게 보기](docs/diagrams/requires-new-account-rollback.png)

| 순서 | 실행 위치 | 확인할 내용 |
| --- | --- | --- |
| 1 | MemberService 프록시 | 회원 가입 트랜잭션 A를 시작합니다. |
| 2 | 실제 MemberService | A에서 회원을 저장하고 계좌 서비스 빈을 호출합니다. |
| 3 | AccountService 프록시 | A를 보류하고 `REQUIRES_NEW`로 새 트랜잭션 B를 시작합니다. |
| 4 | 실제 AccountService | B에서 계좌를 저장한 뒤 `IllegalArgumentException`이 발생합니다. |
| 5 | AccountService 프록시 | B를 롤백하고 A를 재개한 뒤 회원 서비스로 예외를 전달합니다. |
| 6 | 실제 MemberService | `catch`에서 예외를 처리하고 정상 반환합니다. |
| 7 | MemberService 프록시 | 정상 반환을 확인한 뒤 회원 트랜잭션 A를 커밋합니다. |
| 8 | Controller | HTTP `200`과 회원 정보를 반환하며, 계좌는 남지 않습니다. |

`MemberService.createMember` → `AccountService.createAccount` → 회원 서비스의 `catch` 순서로 살펴봐 주세요. 계좌 서비스의 프록시가 트랜잭션 B를 먼저 롤백하고 예외를 전달하면, 회원 서비스가 이 예외를 처리합니다. 회원 서비스가 정상 반환하므로 회원 트랜잭션 A는 커밋됩니다. `catch`를 제거했을 때 회원도 롤백될 수 있는 이유를 함께 생각해 보세요.

| 비교 | A: Self-Invocation | B: 외부 서비스 호출 |
| --- | --- | --- |
| 호출 | `this.createMemberStatus` | `accountService.createAccount` |
| 내부 메서드의 프록시 통과 | 없음 | 있음 |
| `REQUIRES_NEW` 적용 | 안 됨 | 적용됨 |
| 실제 트랜잭션 | 회원과 상태가 A 공유 | 회원 A / 계좌 B 분리 |
| 예외가 회원 서비스 밖으로 전달되나요? | 전달됨 | catch에서 처리됨 |
| DB 결과 | 회원·상태 모두 롤백 | 계좌 롤백, 회원 커밋 |

전파는 이미 진행 중인 트랜잭션과 새로 호출되는 메서드가 어떤 관계를 맺을지 정하는 설정입니다. 이 코드에서 직접 관찰할 옵션을 아래 표로 정리했습니다. **설정이 프록시를 통해 적용되는 경우**를 기준으로 읽어 주세요.

| 옵션 | 의미 | 이 코드의 관찰 지점 |
| --- | --- | --- |
| REQUIRED | 기존 트랜잭션에 참여하며, 없으면 시작합니다. 기본값입니다. | 회원 저장, 정상 이체, 저장소 호출 |
| REQUIRES_NEW | 기존 트랜잭션을 보류하고 독립 트랜잭션을 시작합니다. | 별도 `AccountService.createAccount` |
| NOT_SUPPORTED | 기존 트랜잭션을 보류하고 해당 메서드를 트랜잭션 없이 실행합니다. | `saveAccount` 선언과 내부 호출 시 미적용 비교 |

NOT_SUPPORTED가 적용된 서비스 안에서도 `repository.save()` 자체의 트랜잭션은 따로 시작될 수 있습니다. 서비스의 설정과 저장소 메서드의 설정을 함께 살펴보시면 실제 DB 작업의 경계를 이해하는 데 도움이 됩니다.

### 읽기용 비교 예제는 어떻게 활용하면 좋을까요?

`MemberServiceExample`은 서비스 트랜잭션이 없는 경우를 살펴보는 비교용 클래스이며, HTTP API에는 연결되어 있지 않습니다. 서비스 전체를 묶는 트랜잭션이 없으므로 회원 save와 상태 save가 각각 커밋됩니다. 마지막에 예외가 발생해도 이미 커밋된 두 데이터는 남아 있습니다. `MemberTransactionIntegrationTest.noServiceTransactionLeavesBothCommitted`에서 이 결과를 확인해 보세요.

`MemberServiceTransactionProxyExample`은 프록시의 역할을 설명하는 주석 전용 클래스입니다. 주석의 흐름도를 읽으며 호출 전후에 어떤 일이 일어나는지 확인해 주세요. 실제 예제에서는 스프링이 생성한 프록시를 사용합니다.

## 7. 변경 감지와 readOnly

B에서 가입에 성공한 회원의 `memberId`를 사용해 이름을 바꾸어 보겠습니다. 아래의 `1`은 응답받은 실제 회원 ID로 바꾸어 주세요.

```bash
curl -i -X PATCH http://localhost:8080/tx/members/1 \
  -H 'Content-Type: application/json' -d '{"name":"복습 완료"}'

curl http://localhost:8080/tx/members
```

`MemberService.updateMember`는 트랜잭션 안에서 엔티티를 조회하고 setter를 호출합니다. `save()`를 다시 호출하지 않아도 변경 감지를 통해 커밋 시 DB에 반영됩니다. 반환된 객체의 이름뿐 아니라 DB의 이름도 바뀌었는지 새 GET 요청으로 확인해 주세요. 트랜잭션이 없는 `MemberServiceExample.updateMember`와 비교해 보시면 차이를 이해하기 쉽습니다.

조회 메서드의 `@Transactional(readOnly = true)`는 읽기 의도를 알리고 최적화에 도움을 주는 설정입니다. 다만 모든 DB에서 쓰기를 무조건 차단하는 설정은 아니라는 점을 기억해 주세요. 이 예제의 `modifiedAt`은 자동 갱신되지 않으므로, 변경 감지 실습에서는 수정한 이름이 DB에 반영되었는지 확인해 주세요.

## 8. 격리 수준: 아주 작은 두 요청 실습

자세한 요청과 실행 순서는 **[격리 수준 실습 가이드](examples/isolation/README.md)**에서 안내합니다. 격리 수준은 동시에 실행되는 트랜잭션 사이에서 다른 트랜잭션이 변경한 값을 언제 볼 수 있는지 정하는 설정입니다. 앞에서 학습한 전파와 어떤 차이가 있는지 함께 생각해 보세요.

이 실습에서는 별도의 `isolation_account` 테이블을 사용합니다. 초기 상태는 1번 계좌 잔액이 `1000`이며, 잔액이 `1000` 이상인 계좌는 `1개`입니다.

1. `POST /tx/isolation/reset`으로 초기화해 주세요.
2. 터미널 A에서 `GET /tx/isolation/read-committed?waitSeconds=10`을 호출해 주세요.
3. 서버의 **첫 조회 완료** 로그를 확인해 주세요. 이때 A는 아직 응답을 기다리고 있습니다.
4. 10초 안에 터미널 B에서 `POST /tx/isolation/change`를 호출하고 `204` 응답을 확인해 주세요.
5. A의 응답에서 잔액이 `1000 → 2000`, 개수가 `1 → 2`로 바뀌었는지 확인해 주세요.
6. 두 요청이 모두 끝나면 초기화한 뒤, A의 URL을 다른 격리 수준으로 바꾸어 같은 순서로 비교해 보세요.

| 현상 | 쉬운 설명 | 실습의 관찰 대상 |
| --- | --- | --- |
| Dirty Read | 다른 트랜잭션이 아직 커밋하지 않은 값을 읽습니다. | 롤백될 `9999`가 보이나요? |
| Non-repeatable Read | 같은 행을 다시 읽었을 때 다른 트랜잭션이 커밋한 변경으로 값이 달라집니다. | 잔액 `1000 → 2000` |
| Phantom Read | 같은 조건으로 다시 조회했을 때 새로 커밋된 행이 나타납니다. | 조건 일치 개수 `1 → 2` |

**교안의 일반적인 격리 수준 표와 PostgreSQL의 실제 결과를 구분해서 살펴봐 주세요.** 표준에서 READ_UNCOMMITTED의 Dirty Read와 REPEATABLE_READ의 Phantom Read를 허용하더라도, DB에 따라 해당 현상을 방지할 수 있습니다. [PostgreSQL 공식 설명](https://www.postgresql.org/docs/current/transaction-iso.html)을 기준으로 이 실습에서는 다음 결과를 확인할 수 있습니다.

| 격리 수준과 A의 경로 | PostgreSQL Dirty Read | 잔액 재조회 | 개수 재조회 |
| --- | --- | --- | --- |
| READ_UNCOMMITTED `/read-uncommitted` | 방지됨 | 달라짐 | 달라짐 |
| READ_COMMITTED `/read-committed` | 방지됨 | 달라짐 | 달라짐 |
| REPEATABLE_READ `/repeatable-read` | 방지됨 | 유지됨 | 유지됨 |
| SERIALIZABLE `/serializable` | 방지됨 | 유지됨 | 유지됨 |

PostgreSQL에서는 Dirty Read가 방지되는 과정을 직접 확인해 보겠습니다. `dirty-writer`가 UPDATE를 실행한 뒤 **커밋 전 대기 → 롤백**하는 동안 A에서 `9999`가 보이는지 관찰해 주세요. 자세한 순서는 격리 수준 실습 가이드의 4절을 따라 진행하시면 됩니다.

DB의 실제 조회 결과를 비교할 수 있도록 잔액과 개수를 숫자로 조회합니다. 같은 JPA 엔티티를 반복 조회하면 객체에 저장된 값과 DB의 격리 수준을 혼동할 수 있기 때문입니다. `Thread.sleep`은 두 요청을 직접 겹쳐 실행할 시간을 확보하기 위한 장치이며, 이번 실습에서 흐름을 관찰하는 용도로 이해해 주세요.

이 단순 조회 시나리오에서는 REPEATABLE_READ와 SERIALIZABLE의 결과가 같습니다. 다만 두 수준이 모든 상황에서 동일하게 동작하는 것은 아니라는 점을 기억해 주세요. 이번 실습에서는 세 가지 읽기 현상의 발생 여부를 중심으로 비교합니다.

## 9. 자동 테스트에서는 무엇을 확인하나요?

| 테스트 | 검증 내용 |
| --- | --- |
| `CodeitSpringTxExampleApplicationTests` | 테스트 환경의 스프링 빈과 DB 연결 |
| `account/AccountTransactionTests` | 정상 이체, 예외별 커밋/롤백, 실패 계좌 생성 |
| `member/MemberTransactionIntegrationTest` | 내부 호출 전체 롤백, 별도 계좌 롤백과 회원 커밋, 변경 감지, 서비스 트랜잭션 없는 비교 |
| `isolation/PostgresIsolationIntegrationTest` | 실제 PostgreSQL의 네 격리 수준과 미커밋 값 읽기 방지 |

테스트 코드는 `src/test/java/com/codeit/codeitspringtxexample/` 아래에서 확인하실 수 있습니다. 서비스 프록시의 실제 처리 결과를 관찰하기 위해 테스트 메서드에는 `@Transactional`을 붙이지 않았습니다. 서비스의 커밋이나 롤백이 끝난 뒤 별도 조회로 DB 결과를 검증하는 순서를 살펴봐 주세요.

격리 수준 자동 테스트는 **별도로 만든 테스트 전용 PostgreSQL DB**에서 실행해 주세요. `application-postgres-test.yml`의 `create-drop` 설정은 테이블을 생성하고 종료할 때 삭제하므로, 일반 실습용 DB와 분리해서 준비해 주세요.

```sql
-- 사용자 admin이 준비되어 있다면 PostgreSQL 관리자 세션에서 실행해 주세요.
CREATE DATABASE tx_examples_test OWNER admin;
```

```bash
RUN_POSTGRES_ISOLATION_TESTS=true \
TX_TEST_DB_URL=jdbc:postgresql://localhost:5432/tx_examples_test \
TX_TEST_DB_USERNAME=admin TX_TEST_DB_PASSWORD=q1w2e3r4 \
./gradlew test --rerun-tasks --tests '*PostgresIsolationIntegrationTest'
```

`--rerun-tasks`를 지정하면 이전에 DB 테스트를 건너뛴 결과를 재사용하지 않고 테스트를 다시 실행합니다. 이 테스트는 첫 조회 또는 미커밋 UPDATE 로그를 확인한 뒤 다른 트랜잭션을 실행해 순서를 맞춥니다. 처음 복습하실 때는 서비스 코드와 두 터미널을 사용하는 API 실습부터 살펴보세요. PostgreSQL의 격리 수준을 검증하는 테스트는 실제 PostgreSQL에서 실행해야 합니다.

## 10. 복습할 때 함께 확인해 보세요

- 각 메서드의 `@Transactional`은 실제 호출에서 프록시를 통과하나요?
- 같은 트랜잭션에 참여하는 작업과 새 트랜잭션의 작업을 구분할 수 있나요?
- 예외는 어디서 발생하고 어디서 잡히며, 어느 프록시까지 전달되나요?
- HTTP `500`이어도 커밋되는 예제를 설명할 수 있나요?
- SQL 실행, flush, 커밋의 차이를 DB 조회 결과와 연결할 수 있나요?
- 내부 호출에서 `REQUIRES_NEW`가 무시되는 이유와, 그때 둘 다 롤백되는 조건을 설명할 수 있나요?
- 격리 수준 실습의 두 조회가 **같은 트랜잭션 안**에서 일어나는지 확인하셨나요?
- 표준에서 허용하는 현상과 PostgreSQL이 실제로 허용하는 현상을 구분할 수 있나요?

결과가 예상과 다르다면 이전 요청이 끝났는지, ID와 이메일·전화번호가 올바른지, 현재 데이터가 초기화된 상태인지 차근차근 확인해 주세요. 그다음 서비스의 번호 주석과 트랜잭션 로그를 함께 따라가며 커밋과 롤백이 이루어지는 경계를 찾아보시면 됩니다.
