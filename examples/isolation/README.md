# 격리 수준: 두 요청이 같은 시간에 실행되면 무엇이 보일까요?

이 실습은 **기존 수업 환경인 PostgreSQL**을 기준으로 합니다. 애플리케이션을 실행한 뒤 터미널 A, 터미널 B, 서버 로그 화면을 준비해 주세요. 모든 URL의 포트는 기본값 `8080`입니다.

읽는 요청 A가 트랜잭션을 시작하고 같은 데이터를 두 번 읽습니다. 두 조회 사이에 쓰는 요청 B를 실행해 주세요. `IsolationService`의 각 읽기 메서드에 있는 `@Transactional(isolation = ...)` 한 줄만 다르고 나머지 조회 코드는 같습니다.

## 1. 먼저 알아둘 세 가지 현상

| 현상 | 이번 실습에서 확인할 값 |
| --- | --- |
| Dirty Read | B가 **커밋하지 않은** 9,999원을 A가 읽을 수 있나요? |
| Non-repeatable Read | B가 커밋한 뒤, A가 같은 계좌를 다시 읽으면 1,000원에서 2,000원으로 바뀌나요? |
| Phantom Read | B가 조건에 맞는 계좌를 추가하고 커밋한 뒤, A가 같은 조건으로 조회하면 계좌 수가 1개에서 2개로 바뀌나요? |

같은 트랜잭션 안에서 비교해야 합니다. 서로 독립된 두 GET 요청에서 값이 달라지는 것은 여기서 말하는 Non-repeatable Read에 해당하지 않습니다.

## 2. READ_COMMITTED에서 두 현상 관찰

각 회차를 시작하기 전에 이전 요청이 모두 끝났는지 확인해 주세요. 초기화는 진행 중인 요청이 모두 끝난 뒤에 실행해 주세요.

**터미널 B — 초기화:**

```bash
curl -i -X POST http://localhost:8080/tx/isolation/reset
```

`204 No Content`이면 초기화가 끝난 상태입니다. 별도 `isolation_account` 테이블에 1번 계좌(1,000원)만 남습니다. 회원/일반 계좌 예제의 데이터는 바꾸지 않습니다.

**터미널 A — 읽기 시작:**

```bash
curl 'http://localhost:8080/tx/isolation/read-committed?waitSeconds=10'
```

A는 응답을 바로 보내지 않습니다. 서버 로그에서 다음 표시를 확인해 주세요.

```text
[isolation] READ_COMMITTED 첫 조회 완료: balance=1000, count=1. 10초 후 다시 조회합니다.
```

**터미널 B — A가 기다리는 10초 안에 변경:**

```bash
curl -i -X POST http://localhost:8080/tx/isolation/change
```

B는 1번 계좌 잔액을 2,000원으로 바꾸고 2번 계좌(1,000원)를 추가합니다. B의 `204` 응답은 트랜잭션 커밋까지 끝났다는 뜻입니다. A가 두 번째 조회를 하기 전에 B의 응답이 와야 합니다.

**터미널 A — 최종 응답:**

```json
{
  "level": "READ_COMMITTED",
  "firstBalance": 1000,
  "secondBalance": 2000,
  "firstCount": 1,
  "secondCount": 2
}
```

- `1000 → 2000`: 같은 계좌를 재조회했는데 값이 달라졌습니다. Non-repeatable Read입니다.
- `1 → 2`: `balance >= 1000` 조건을 재조회했는데 새 행이 나타났습니다. Phantom Read입니다.

값이 바뀌지 않았다면 첫 조회 로그를 본 **뒤**, A의 대기가 끝나기 **전**에 B를 실행했는지 확인해 주세요. 시간이 부족하면 `waitSeconds=30`을 사용해 보세요. 허용 범위는 1~30초입니다.

## 3. 나머지 격리 수준도 같은 순서로 비교

매번 `reset`으로 초기화하고, A의 URL만 다음 표처럼 바꿔 주세요. 나머지 순서는 `A 시작 → 첫 조회 로그 → B change → A 응답`으로 같습니다.

| A의 URL 마지막 경로 | PostgreSQL 잔액 첫 번째 → 두 번째 | 계좌 수 첫 번째 → 두 번째 |
| --- | --- | --- |
| `/read-uncommitted` | `1000 → 2000` | `1 → 2` |
| `/read-committed` | `1000 → 2000` | `1 → 2` |
| `/repeatable-read` | `1000 → 1000` | `1 → 1` |
| `/serializable` | `1000 → 1000` | `1 → 1` |

예를 들어 REPEATABLE_READ는 다음과 같이 시작해 주세요.

```bash
curl -i -X POST http://localhost:8080/tx/isolation/reset
curl 'http://localhost:8080/tx/isolation/repeatable-read?waitSeconds=10'
```

두 번째 명령이 기다리는 사이 **다른 터미널**에서 `change`를 호출해 주세요. A가 이전 값을 본다고 해서 B의 변경이 롤백된 것은 아닙니다. B는 커밋했고, A는 자신의 격리 수준에 따라 이전 상태를 보고 있습니다. A가 끝난 뒤 새 읽기 요청을 하면 2,000원/2개가 보입니다.

이 단순한 읽기 실습에서는 REPEATABLE_READ와 SERIALIZABLE의 결과가 같습니다. 모든 상황에서 두 수준이 같다는 뜻은 아닙니다. 이 실습에서는 세 가지 읽기 현상을 중심으로 두 수준의 결과를 비교해 보세요.

## 4. Dirty Read는 왜 보이지 않을까요?

**PostgreSQL은 READ_UNCOMMITTED를 READ_COMMITTED처럼 처리합니다.** 따라서 이 DB에서는 Dirty Read가 발생하지 않습니다. 가장 낮은 수준에서도 미커밋 값이 보이지 않는다는 점을 직접 확인해 보세요.

먼저 이전 요청이 모두 끝났는지 확인하고 초기화해 주세요.

```bash
curl -i -X POST http://localhost:8080/tx/isolation/reset
```

**터미널 B — 이번에는 쓰기를 먼저 시작:**

```bash
curl -i -X POST 'http://localhost:8080/tx/isolation/dirty-writer?waitSeconds=20'
```

서버 로그에서 다음 표시가 나온 뒤 A를 실행해 주세요.

```text
[isolation] 미커밋 잔액 9999 저장. 지금 A에서 read-uncommitted를 호출하세요.
```

B는 `flush()`로 UPDATE SQL을 실행했지만 아직 커밋하지 않았습니다. **flush와 commit은 다릅니다.**

**터미널 A — B가 기다리는 동안 조회:**

```bash
curl 'http://localhost:8080/tx/isolation/read-uncommitted?waitSeconds=1'
```

예상 응답은 `firstBalance=1000`, `secondBalance=1000`, `firstCount=1`, `secondCount=1`입니다. 9,999원이 보이지 않습니다. B는 20초 뒤 의도적인 런타임 예외로 HTTP `500`을 반환하고 변경을 롤백합니다. 두 요청이 모두 끝날 때까지 기다려 주세요.

## 5. 암기용 표와 실제 DB 결과를 구분하기

아래 표의 "허용"은 표준에서 **반드시 막도록 요구하지는 않는 현상**이라는 뜻입니다. 어떤 DB에서 반드시 발생한다는 뜻은 아닙니다.

| 격리 수준 | 표준: Dirty Read | 표준: Non-repeatable Read | 표준: Phantom Read | PostgreSQL의 차이 |
| --- | --- | --- | --- | --- |
| READ_UNCOMMITTED | 허용 | 허용 | 허용 | Dirty Read를 막습니다. READ_COMMITTED처럼 동작합니다. |
| READ_COMMITTED | 방지 | 허용 | 허용 | 이 실습에서 나머지 두 현상을 관찰합니다. |
| REPEATABLE_READ | 방지 | 방지 | 허용 | Phantom Read까지 막습니다. |
| SERIALIZABLE | 방지 | 방지 | 방지 | 이 실습에서 세 현상 모두 보이지 않습니다. |

H2 등 다른 DB로 실행하면 일부 결과가 다를 수 있습니다. DB별로 차이가 있으므로 사용하시는 DB의 격리 수준 설명과 함께 결과를 확인해 주세요. 이 실습의 기준은 [PostgreSQL 공식 격리 수준 문서](https://www.postgresql.org/docs/current/transaction-iso.html)입니다.

## 6. 코드는 이 순서로 읽어 보세요

1. `IsolationAccount`: 초기 데이터와 실습 ID 1, 2를 확인해 주세요.
2. `IsolationAccountRepository`: 잔액 숫자 조회와 `balance >= 1000` 개수 조회를 확인해 주세요. 엔티티를 다시 가져오는 대신 숫자를 조회해 매번 DB SQL을 실행합니다.
3. `IsolationService`: 네 `@Transactional(isolation=...)`과 공통 `observe()`의 `조회 → 대기 → 재조회` 순서를 읽어 보세요. `observe()`에는 별도 트랜잭션 설정이 없습니다. 바깥 public 메서드가 프록시를 통과하며 시작한 트랜잭션을 그대로 사용합니다.
4. 같은 클래스의 `change()`와 `dirtyWriter()`: "커밋된 변경"과 "아직 커밋되지 않은 변경"을 구분해 보세요.
5. `IsolationController`: 서로 다른 HTTP 요청 A와 B가 각각 서비스를 호출하므로 서로 다른 트랜잭션으로 실행된다는 점을 확인해 주세요.

확인 질문: "B가 SQL을 실행했나요?"와 "B가 커밋했나요?"는 왜 다른 질문인가요? A의 트랜잭션이 끝나기 전/후에 같은 값을 읽었을 때 무엇이 달라지나요?
