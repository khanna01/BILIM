# WBS 5.3 연체·반납 임박 집계 실행과 검증

2026-12-21 [#70](https://github.com/khanna01/BILIM/pull/70)에서 집계 Step을 READ COMMITTED로 바꿨다. [#92](https://github.com/khanna01/BILIM/pull/92)에서 관리자 화면을 연결하고, 12/22 [#102](https://github.com/khanna01/BILIM/pull/102)에서 정기 집계 표시를 강조했다. [인수 시험 34번의 환경](README.md#사용자-인수-시험)도 함께 확인한다.

[ADM-12](https://app.notion.com/p/431157a57f6f81a88020e1b5d8362252) · [이슈 #68](https://github.com/khanna01/BILIM/issues/68) · [관리자 API](../api/ADMIN.md#연체반납-임박-집계-adm-12) · [재실행 정책](../database/TRANSACTIONS.md)

## 집계 기준

매일 한국 시간 오전 9시에 관리자가 확인할 연체·반납 임박 명단을 저장한다. 기본 임박 범위는 24시간이다. 예를 들어 오전 9시에 연체였던 대여가 오전 10시에 반납 완료되면 오전 9시 명단에는 그대로 남는다. 다른 연체나 이용 정지가 없다면 회원은 다시 대여할 수 있다.

| 기준시각 당시의 대여 상태 | 집계 결과 |
|---|---|
| 대여 시작 전 또는 반납 완료 | 제외 |
| 기한이 지났고 유효한 신청 없음 | OVERDUE, 기준시각까지 계산 |
| 기한을 넘겨 신청하고 관리자 확인 대기 중 | OVERDUE, 신청 시각까지 계산 |
| 기한 이전 또는 기한과 같은 시각에 신청하고 대기 중 | 제외 |
| 유효한 신청이 없고 기한이 기준시각부터 임박 기간 끝까지인 경우 | DUE_SOON, 양 끝 포함 |

취소·반려가 기준시각까지 처리됐으면 해당 신청은 제외하고 판정한다. 같은 회차를 다시 계산할 때도 당시 상태를 사용한다.

## 로컬에서 실행하기

1. Java 21과 별도 MySQL 테스트 DB를 준비한다. 빈 DB에는 [업무 스키마](../database/schema.sql)와 [Spring Batch 6.0.6 메타데이터](../database/spring-batch-mysql.sql)를 순서대로 적용한다. 기본 DB명은 bilim이다. 기존 업무 DB는 [메타데이터 준비 절차](../database/README.md#spring-batch-메타데이터-준비-adm-12)를 따른다. 조회 API에도 메타데이터가 필요하다.
2. backend/.env.example을 참고해 backend/.env의 DB 접속값과 JWT 설정을 준비한다. 테스트는 실제로 Job을 실행하고 데이터를 커밋하므로 운영 DB와 분리한다.
3. 자동 실행은 기본적으로 꺼져 있다. 정기 실행을 확인하려면 아래 값을 backend/.env에 넣고 backend 디렉터리에서 `sh mvnw spring-boot:run`을 실행한다. 직접 실행하는 .env는 Java properties 형식이므로 cron 값에 따옴표를 붙이지 않는다.

```properties
RENTAL_ATTENTION_ENABLED=true
RENTAL_ATTENTION_CRON=0 0 9 * * *
RENTAL_ATTENTION_ZONE=Asia/Seoul
RENTAL_ATTENTION_HOURS=24
```

- 로컬에서 빠르게 확인하려면 cron을 `0 * * * * *`로 바꿔 매분 0초에 실행되는지 확인한다. 확인 후 자동 실행을 끄거나 원래 설정으로 복구하고 재시작한다.
- 서버 기동 직후 Job을 실행하지 않는다. 예정 시각이 한국 오전 9시이면 조금 늦게 시작돼도 해당 날짜 UTC 00시를 저장한다. 서버가 꺼졌거나 앞선 실행이 길어져 놓친 회차를 자동으로 보충하지 않는다.
- Docker Compose로 띄울 때는 레포 루트의 `.env`에 같은 값을 넣는다. 비워 두면 위 기본값을 쓰고 자동 실행은 꺼진다.

## 서버 적용 체크리스트

아래는 배포 담당자가 이미 데이터가 있는 서버에 적용할 절차다. DB 볼륨이 비어 있는 첫 실행에서는 Compose가 2번까지 자동으로 한다.

1. **DB 확인.** DataGrip에서 서비스 연결과 대상 스키마를 확인한 뒤 아래 읽기 전용 SQL을 실행한다. 업무 테이블인 `rental_attention_snapshots`가 있어야 한다.

   ```sql
   SELECT TABLE_NAME
   FROM information_schema.TABLES
   WHERE TABLE_SCHEMA = 'bilim'
     AND (TABLE_NAME = 'rental_attention_snapshots' OR LEFT(TABLE_NAME, 6) = 'BATCH_')
   ORDER BY TABLE_NAME;
   ```

2. **메타데이터 설치.** BATCH_ 테이블이 없으면 DB 담당자가 `bilim` 스키마를 선택하고 [공식 DDL](../database/spring-batch-mysql.sql)을 한 번 실행한다. 기존 `schema.sql`은 재실행하지 않는다. 일부만 있거나 이미 설치돼 있다면 먼저 공식 DDL과 대조한다. 설치 후 위 SQL로 업무 테이블 1개와 공식 메타데이터 테이블 9개를 확인한다. Compose 서버에서는 백업한 뒤 아래 명령으로도 설치할 수 있다.

   ```bash
   docker compose exec -T db sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ubilim bilim' < docs/database/spring-batch-mysql.sql
   ```

3. **자동 실행 설정.** `compose.yaml`이 환경변수 네 개를 backend에 전달한다. 서버의 루트 `.env`에 `RENTAL_ATTENTION_ENABLED=true`를 넣는다. 실행 시각, 시간대, 임박 기간은 바꿀 때만 넣는다. `spring.batch.job.enabled=false`는 앱 시작 시 즉시 실행을 막는 설정이므로 유지한다.
4. **배포 및 확인.** Compose 변경은 자동 배포를 보류시킨다. [서버 배포 절차](../deploy/README.md)를 따라 새 설정과 백엔드 이미지를 적용하고, 다음 예약 시각 이후 아래 SQL과 API로 검증한다. 스케줄을 중단하려면 서버에서 활성화 값을 false로 바꿔 백엔드 컨테이너를 재생성한다. 기존 집계 이력과 테이블은 유지한다.

## 결과 확인

관리자 토큰으로 아래 두 경로를 조회한다. 관리자 화면 연동은 후속 작업이다. 연동 시 snapshotAt을 한국 시각으로 변환해 표시하고 상세 이동 시 현재 대여를 다시 조회한다. 회원의 실시간 대여 제한은 RentalValidator가 별도로 판정한다.

```http
GET /api/v1/admin/rental-attention/summary
GET /api/v1/admin/rental-attention?type=OVERDUE&page=1&size=20
```

같은 기준시각의 요약 overdueCount와 OVERDUE 목록 total이 일치해야 한다. DUE_SOON도 같은 방식으로 확인한다. 최초 성공 전에는 기준시각이 null이고 0건으로 성공하면 기준시각은 존재한다. 집계 대상이 사라진 경우에도 이전 회차로 돌아가지 않는다.

실행 ID와 처리 건수는 다음 읽기 전용 SQL로 확인한다. write_count에는 삭제한 건수를 포함하지 않는다.

```sql
SELECT e.JOB_EXECUTION_ID, e.STATUS, p.PARAMETER_VALUE AS snapshot_at_utc,
       s.WRITE_COUNT, e.START_TIME, e.END_TIME
FROM BATCH_JOB_INSTANCE i
JOIN BATCH_JOB_EXECUTION e ON e.JOB_INSTANCE_ID = i.JOB_INSTANCE_ID
JOIN BATCH_JOB_EXECUTION_PARAMS p ON p.JOB_EXECUTION_ID = e.JOB_EXECUTION_ID
    AND p.PARAMETER_NAME = 'snapshotAt'
LEFT JOIN BATCH_STEP_EXECUTION s ON s.JOB_EXECUTION_ID = e.JOB_EXECUTION_ID
WHERE i.JOB_NAME = 'rentalAttentionJob'
ORDER BY e.JOB_EXECUTION_ID DESC
LIMIT 10;
```

## 장애와 재집계

아래 메서드는 Spring Bean인 RentalAttentionJobRunner의 내부 호출 방식이다. 외부 실행용 HTTP API는 제공하지 않는다.

| 상황 | 동작 |
|---|---|
| 최초 실행 | run(cutoff)로 예정 시각을 Instant로 전달한다. |
| 같은 요청이 다시 도착 | 완료된 실행 기록을 반환한다. 같은 회차를 중복 저장하지 않는다. |
| 완료 후 명시적 교체 | regenerate(완료 실행 ID)를 호출한다. 현재 임박 기간으로 다시 계산한다. 동일 ID로 반복하면 같은 재집계 기록을 반환한다. |
| FAILED 또는 STOPPED | 원인을 해소한 뒤 실패한 호출을 같은 인자로 다시 실행한다. 최초 시도 때의 기준시각과 임박 기간을 유지한다. |
| 이미 실행 중 | 같은 기준시각의 동시 요청은 대기하지 않고 거절한다. 비정상 종료 뒤 STARTED 등이 남으면 실제 실행 여부와 이력을 먼저 확인한다. 자동 복구하지 않는다. |

대여 시작·종료 시각과 신청·처리 시각으로 과거 회차를 복원한다. 재집계 중 삭제와 삽입은 하나의 트랜잭션으로 처리한다. 집계 Step은 READ COMMITTED로 실행해 새 대여와 반납을 막지 않는다. 다만 명단에 들어간 대여의 반납 완료는 외래 키 잠금 때문에 집계가 커밋될 때까지 잠시 기다린다. 실행 이력은 최신 성공 회차 조회와 중복 방지에 쓰이므로 스냅샷과 무관하게 일괄 삭제하면 안 된다.

## 회귀 테스트

새 테스트 DB에서 스케줄을 끄고 backend 디렉터리에서 실행한다. 실제 Job과 관리자 API를 함께 검증하는 테스트는 과거 시각의 데이터를 만들기 때문에 기존 성공 이력이 없는 전용 DB를 사용한다.

```sh
sh mvnw -Dtest=RentalAttentionSnapshotTest,RentalAttentionJobTest,RentalAttentionSchedulerTest,AdminRentalAttentionQueryTest,AdminRentalAttentionControllerTest,AccessControlTest test
```

| 검증 지점 | 테스트 |
|---|---|
| RNT-17의 기한 경계, 취소·반려, 임박 양 끝값, 과거 시점 복원 | RentalAttentionSnapshotTest |
| 같은 회차 반복, 동시 요청, 실패 롤백, 재시작, 0건, 처리 건수 | RentalAttentionJobTest |
| 집계가 끝나기 전의 새 대여와 반납, 정각 기준시각의 요약 조회 | RentalAttentionJobTest |
| 실제 집계 후 반납 및 재집계, 실시간 제한 해소, 관리자 요약·목록 응답 | RentalAttentionJobTest.regeneratedSnapshotRemainsVisibleAfterLiveRestrictionIsLifted |
| 비활성화, 한국 시각 변환, 중복·오류 이후 다음 예약 | RentalAttentionSchedulerTest |
| 최신 성공 회차, 0건, 필터, 정렬과 페이지, 잘못된 입력 | AdminRentalAttentionQueryTest, AdminRentalAttentionControllerTest |
| 미인증 401, 회원 403, 관리자 200 | AccessControlTest |

실패 복구 테스트는 의도적으로 예외를 발생시킨다. 최종 판정은 Maven 테스트 결과를 기준으로 한다.
