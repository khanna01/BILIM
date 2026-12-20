# 동시 대여·반납 경합 테스트

같은 물품에 요청이 한꺼번에 몰려도 대여가 한 건만 만들어지는지 실제 MySQL에서 확인합니다.

- 테스트: `backend/src/test/java/com/ssafy/bilim/rental/RentalConcurrencyTest.java`
- 이슈 #22, WBS 4.2, 요구사항 RNT-08·NFR-04 / 분실 처리는 이슈 #61

## 확인하는 것

| 상황 | 기대 결과 |
|---|---|
| 서로 다른 회원 20명이 같은 물품을 동시에 대여 | 성공 1건, 나머지 19건은 409 업무 오류. 대여 1건, 상태 이력 1건 |
| 같은 회원이 같은 물품을 동시에 10번 대여 | 성공 1건, 나머지 9건은 409 업무 오류. 대여 1건, 상태 이력 1건 |
| 반납이 끝난 뒤 새 대여 1건과 지난 신청의 완료 요청 5건이 동시에 도착 | 새 대여는 성공하고 유지됨. 지난 신청 5건은 모두 `RETURN_CONFLICT`(409) |

세 상황을 각각 10번씩 반복합니다.

### 대여 중 분실 처리와 겹칠 때 (#61)

| 먼저 온 요청 → 뒤에 온 요청 | 기대 결과 |
|---|---|
| 반납 완료 → 분실 처리 | 반납은 완료되고 분실은 `ITEM_STATUS_NOT_CHANGEABLE`. 돌려받은 물품이 분실로 바뀌지 않음 |
| 분실 처리 → 반납 완료 | 물품은 분실, 신청은 반려, 대여는 미반납. 반납 완료는 `RETURN_CONFLICT` |
| 반납 신청 → 분실 처리 | 둘 다 성공하고, 방금 들어온 신청도 반려됨 |
| 대여 → 대여 가능한 물품의 분실 처리 | 대여는 성공하고 분실은 `ACTIVE_RENTAL_EXISTS` |
| 분실 처리 → 같은 회원이 다른 물품 대여 | 신청이 반려되어 연체가 되므로 새 대여는 `OVERDUE_RENTAL_EXISTS` |

다섯 상황도 10번씩 반복합니다. 앞 요청이 잠금을 기다리기 시작한 뒤에 다음 요청을 보내므로, 겹치면서도 순서가 정해집니다. 이력 저장이 실패하면 분실과 반려가 모두 되돌려지는지도 한 번 확인합니다.

서비스 메서드를 직접 호출하므로 로그인과 HTTP 구간은 거치지 않습니다. 409는 업무 오류에 지정된 HTTP 상태로 확인합니다.

## 정말 동시에 부딪히게 하는 방법

스레드를 함께 출발시키기만 하면 우연히 차례대로 실행되어도 테스트가 통과합니다. 그래서 다음 순서로 실행합니다.

1. 테스트가 물품 행을 먼저 잠급니다(`SELECT … FOR UPDATE`).
2. 요청을 모두 보내고, DB 안에서 잠금을 기다리는 트랜잭션 수가 요청 수와 같아질 때까지 확인합니다.
3. 모두 기다리는 것을 확인한 뒤 잠금을 풉니다. 한 건이라도 대기하지 않으면 테스트는 실패합니다.

기다리는 곳은 상황마다 다릅니다. 대여와 반납은 회원 행을 먼저 잠그고 물품 행을 잠급니다.

- 회원 20명 동시 대여: 20건이 모두 물품 행에서 기다립니다.
- 같은 회원 10번 대여: 1건은 물품 행에서, 나머지 9건은 그 회원 행에서 기다립니다.
- 새 대여와 지난 신청 5건: 새 대여와 완료 요청 1건은 물품 행에서, 나머지 완료 요청 4건은 이전 대여자의 회원 행에서 기다립니다.

## 실행 방법

Java 21과 MySQL이 필요합니다. 대기 중인 트랜잭션을 조회하므로 DB 계정에 `PROCESS` 권한과 `performance_schema` 조회 권한이 있어야 합니다(로컬 root는 모두 있음).

### 처음 한 번: 전용 DB 만들기

`schema.sql`에는 `USE bilim;`이 있어 그대로 실행하면 개발용 `bilim` DB에 들어갑니다. 아래처럼 DB를 바꾸는 두 줄을 빼고 넣습니다. 저장소 루트에서 실행하며, 포트와 계정은 자기 환경에 맞춥니다.

```bash
mysql -h127.0.0.1 -P3306 -uroot -p -e "CREATE DATABASE bilim_race CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
```

```bash
grep -viE '^(CREATE DATABASE|USE) ' docs/database/schema.sql | mysql -h127.0.0.1 -P3306 -uroot -p bilim_race
```

### 테스트 실행

`backend` 폴더에서 한 줄로 실행합니다.

```bash
RENTAL_RACE_DB_URL='jdbc:mysql://127.0.0.1:3306/bilim_race?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true' RENTAL_RACE_DB_USERNAME=root RENTAL_RACE_DB_PASSWORD='비밀번호' sh ./mvnw test -Dtest=RentalConcurrencyTest
```

`Tests run: 81, … Skipped: 0`이 나오면 건너뛰지 않고 실행한 것입니다. `RENTAL_RACE_DB_URL`이 없으면 테스트를 건너뜁니다.

- 매번 새 회원과 물품을 만들므로 DB를 비우지 않고 다시 실행할 수 있습니다.
- 접속한 DB 이름이 `_race`로 끝나지 않으면 데이터를 넣기 전에 실패합니다.

## 결과

### 분실 처리 추가 (2026-12-20, #61)

MySQL 8.0.45, Java 21.0.7에서 81개가 모두 통과했습니다(건너뜀 0). 저장소 밖 복사본에서 보호 장치를 하나씩 빼면 해당 테스트가 10번 중 10번 실패합니다.

| 뺀 것 | 결과 |
|---|---|
| 회원 행 잠금 | 같은 회원의 다른 물품 대여가 기다리지 않아 실패 |
| 관리자가 본 대여(`rentalId`)와의 비교 | 방금 반납된 물품이 분실로 바뀌어 실패 |

### 동시 대여·반납 (2026-12-19, #22)

환경: MacBook Air, MySQL 8.0.45, Java 21.0.7. 설계 기준인 MySQL 8.4에서는 실행하지 않았습니다.

명령을 5번 연속 실행했고 매번 30개가 모두 통과했습니다.

```text
Tests run: 30, Failures: 0, Errors: 0, Skipped: 0
```

| 상황 | 성공 | 실패 | 반복 |
|---|---|---|---|
| 회원 20명 동시 대여 | 1건 | `ITEM_NOT_AVAILABLE` 19건 | 50회 모두 통과 |
| 같은 회원 10번 동시 대여 | 1건 | `ITEM_NOT_AVAILABLE` 9건 | 50회 모두 통과 |
| 새 대여와 지난 신청 5건 동시 | 새 대여 1건 | `RETURN_CONFLICT` 5건 | 50회 모두 통과 |

처음 두 상황의 오류 코드는 같은 코드를 따로 10회씩 실행해 집계한 값입니다. 테스트는 `ITEM_NOT_AVAILABLE`과 `ACTIVE_RENTAL_EXISTS`(둘 다 409)만 허용합니다.

### 보호 장치를 빼면 어떻게 되는가

테스트가 잘못된 코드를 잡아내는지 보려고, 저장소 밖 복사본과 별도 DB에서 보호 장치를 빼고 20명 동시 대여를 10회씩 실행했습니다.

| 상태 | 결과 |
|---|---|
| 원래 코드 | 성공 1건, `ITEM_NOT_AVAILABLE` 19건 |
| 물품 행 잠금(`FOR UPDATE`)만 제거 | 성공 1건, `ACTIVE_RENTAL_EXISTS` 19건. DB 유일 키 `uq_rental_active_item`이 막음 |
| 물품 행 잠금과 유일 키를 모두 제거 | DB 교착 오류(`DeadlockLoserDataAccessException`)로 10회 모두 테스트 실패 |

물품 행 잠금이 먼저 막고, 잠금이 빠져도 유일 키가 한 번 더 막습니다.

## 기존 `RentalMySqlTest`가 확인하는 것

경합과 관련된 테스트는 두 개이며, 새 테스트에서 겹쳐 만들지 않았습니다. 2026-12-19에 빈 임시 MySQL 8.0.45에서 실행해 9개 모두 통과했습니다(건너뜀 0).

| 기존 테스트 | 확인하는 것 |
|---|---|
| `onlyOneConcurrentRequestCanRent` | 회원 2명이 동시에 대여하면 한 명만 성공 |
| `concurrentApplicationsAndCompletionsOnlySucceedOnce` | 반납 신청 2건이 동시에 오면 1건만 접수(`RETURN_PENDING`), 완료 2건이 동시에 오면 1건만 처리(`RETURN_CONFLICT`), 같은 회원이 다시 빌린 뒤 지난 신청을 완료해도 새 대여는 유지 |

이 테스트는 스레드를 함께 출발시키는 방식이라 DB 안에서 겹쳤는지까지 확인하지는 않습니다. 새 테스트는 요청 수를 20건으로 늘리고, 겹침을 확인하고, 새 대여와 지난 신청이 **동시에** 오는 경우를 더했습니다.

기존 테스트를 실행하려면 빈 `rental_test` DB에 위와 같은 방법으로 테이블을 만들고, 그 DB에 권한이 있는 `rental_test` 계정을 준비합니다. 고정된 ID를 쓰므로 다시 실행할 때는 DB를 새로 만들어야 합니다.

```bash
RENTAL_TEST_MYSQL_PORT=3306 RENTAL_TEST_MYSQL_PASSWORD='비밀번호' sh ./mvnw test -Dtest=RentalMySqlTest
```

## 정하지 않은 것

RNT-08의 「수량 차감」을 이 테스트로 갈음할지는 팀에서 정해야 합니다. DB는 물품을 한 개씩 관리하며 수량 칸이 없습니다.
