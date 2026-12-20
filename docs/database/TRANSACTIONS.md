# 트랜잭션·조회·동시성 규칙 v1

이 문서는 서비스 구현 계약이다. DDL만으로 권한·상태 전이·교차 테이블 동기화가 자동 보장되지 않는다. MySQL 8.4/InnoDB, UTC 연결, 서버 시각을 사용한다.

## 공통

- 잠금 순서: 대여자 members → items → rentals → return_requests → rental_queue. 여러 행은 같은 종류 내 ID 순서. 관리자의 본인 행을 업무 잠금으로 잡지 않는다.
- 대상 ID 사전 조회 후 잠근 상태에서 소유권·역할·이용 상태·기한·신청 상태를 재검증한다. 시간 기준은 잠금 후 한 번 정한다.
- 격리 수준은 서비스에서 READ COMMITTED로 명시하는 설계다. 회원별 대여·신청·완료·정지·탈퇴는 동일 회원 잠금을 사용하여 실시간 연체 재검증을 직렬화한다.
- 권한은 토큰의 서명·만료와 세션 활성 및 회원 현재 상태를 검증한다. 관리자 변경은 관리자 역할을 요구한다.
- 조건부 UPDATE의 변경 건수는 1이어야 한다. UNIQUE 충돌은 경쟁 실패로 처리하고 다른 SQL 오류를 무조건 409로 숨기지 않는다. 교착·잠금 초과는 제한된 재시도 또는 일시 오류를 응답한다.

## 대여

1. 회원 행 잠금 → MEMBER/ACTIVE, 현재 연체 없음 검사.
2. 실물 잠금 → AVAILABLE, 미종료 대여 없음, 1~7일 정수 검사.
3. available_from이 NULL이면 일반 대여. 값이 있으면 서버 시각이 오픈 이후이고 대기열 작업자의 정당한 요청인지 확인한다. 일반 대여 API 우회 금지.
4. rented_at=서버 성공 기준시각, due_at=기준시각+선택 일수. 이름·관리번호 스냅샷 저장.
5. rentals INSERT → items RENTED → item_status_history INSERT. 대기열 경로라면 요청 SUCCEEDED·rental_id·processed_at 기록까지 한 트랜잭션.
6. 실패 시 전부 롤백. active_item_id UNIQUE가 동일 실물 미종료 최대 1건을 추가 보호한다.

## 반납 신청 및 연체

- 회원→물품→대여 잠금. 본인 미종료 대여인지 검사한다. LOST 상태에서는 새 반납 신청을 거절한다. 물건을 찾았다는 관리자 확인으로 RENTED 복원 후 신청한다. 관리자가 직접 회수한 경우에도 이 복원→회원 신청→관리자 확인 경로를 따른다.
- PENDING 신청을 서버 시각으로 INSERT한다. due_at/returned_at/실물 상태는 변경하지 않는다.
- 신청 대기라서 신규 대여가 무조건 금지되는 것은 아니다. 기한 내 신청은 현재 연체가 아니므로 다른 실물 대여는 가능하다. 해당 실물 재대여와 탈퇴는 여전히 불가하다.
- 아래 쿼리와 동일한 정의를 목록·신규 대여 제한·집계에서 공유한다. :as_of는 서버가 정한 UTC 바인딩 값이다.

```sql
-- 현재 연체: 기한 내 유효 신청이면 제외, 늦은 신청이면 완료까지 연체
SELECT r.*, COALESCE(rr.requested_at, :as_of) AS overdue_evaluation_at
FROM rentals r
LEFT JOIN return_requests rr
  ON rr.rental_id = r.id AND rr.status = 'PENDING'
WHERE r.returned_at IS NULL
  AND COALESCE(rr.requested_at, :as_of) > r.due_at;

-- 완료 후 지연 반납
SELECT * FROM rentals
WHERE returned_at IS NOT NULL AND return_effective_at > due_at;

-- 반납 임박: 신청 없는 미종료 대여만
SELECT r.* FROM rentals r
WHERE r.returned_at IS NULL
  AND r.due_at >= :as_of AND r.due_at <= :soon_until
  AND NOT EXISTS (SELECT 1 FROM return_requests q
    WHERE q.rental_id = r.id AND q.status = 'PENDING');
```

현재 연체 회원 수는 위 결과의 COUNT(DISTINCT member_id)이다. 취소·반려 행은 조인에 포함하지 않는다. 초과 시간은 평가시각-due_at으로 계산한다. 완료 후에는 관리자 대기 시간이 아니라 인정 시각-due_at이다.

## 관리자 완료

1. 신청의 대여자·실물 식별 후 공통 순서로 잠금. 관리자·PENDING·같은 대여 미종료 재검증.
2. 관리자가 실제 회수 확인 후 회수 물품 상태 AVAILABLE 또는 REPAIR를 선택한다. 파손이면 REPAIR, 상태 변경 사유 필수. 별도 DAMAGED 신청·검사 결과 필드는 없다.
3. 신청 COMPLETED 및 resolved_by/resolved_at 기록.
4. rentals.returned_at=처리 시각, return_effective_at=그 신청 requested_at. UPDATE는 rental_id와 returned_at IS NULL 조건을 함께 사용한다.
5. 물품 상태 변경, 상태 이력 기록, 필요 시 내부 메모 기록. 전체를 한 트랜잭션으로 완료한다.
6. 동일 신청 재요청은 이미 완료 결과 반환 또는 일관된 409로 응답한다. 과거 신청으로 현재의 다른 대여를 종료하지 않는다.

## 취소·반려·분실

- 일반 취소·반려 화면은 추가 기능. PENDING에서만 CANCELLED/REJECTED로 변경하며 처리자·시간을 기록한다. 반려 공개 사유 필수.
- 취소/반려는 대여·기한을 유지하고 신청의 반납 인정 효력을 없앤다. 원래 기한으로 연체가 다시 발생할 수 있다. 재신청은 새 ID·새 requested_at을 사용한다.
- 대여 중 RENTED→LOST는 관리자 사유를 기록하고 대여를 미종료 유지한다. 대기 신청이 있다면 같은 트랜잭션에서 REJECTED·공개 사유·처리자·시각을 기록하여 인정 효력을 제거한다. 이 필수 분실 정합성 경로는 추가 반려 화면 미구현이어도 존재한다.
- 분실 후 대여자가 물건을 다시 보유하면 LOST→RENTED. 실제 관리자 회수는 신청→확인으로 종료하며 AVAILABLE/REPAIR를 선택한다.
- 미종료 대여 없는 물품은 AVAILABLE↔REPAIR, AVAILABLE↔LOST 및 AVAILABLE/REPAIR/LOST→DISPOSED만 수동 허용한다. 대여 중 상태만 AVAILABLE로 바꿔 반납을 우회하지 않는다. DISPOSED는 최종 상태.
- 완료·취소·반려·분실 경합은 동일 행 잠금으로 직렬화한다. 종료된 신청 재처리를 거절한다.

## 탈퇴·인증

- 회원 행 잠금 후 본인 비밀번호 검증(겹친 비밀번호 변경의 최신 값으로 확인), 미종료 대여 current read 검사. 대여와 탈퇴는 같은 회원 잠금으로 직렬화한다.
- 미종료가 없으면 WITHDRAWN·withdrawn_at, 전체 세션 revoked_at, 재설정 토큰 used_at, WAITING 대기열 FAILED(`MEMBER_WITHDRAWN`)를 기록한다. 대기열 행을 바꾸면 DB가 외래 키를 확인하려고 물품 행도 잠그므로, 대기 중인 접수의 물품을 ID 순서로 먼저 잠근 뒤 바꾼다(작업자와의 교착 방지). 회원 상태 이력도 기록한다.
- 로그인·갱신·모든 민감 요청은 현재 회원 상태 확인. 일반 로그아웃은 현재 세션만 종료한다. 동시 로그인 허용. 로그인은 비밀번호 대조 후 회원 행을 잠가 탈퇴하지 않았고 해시가 그대로인지 다시 확인한 다음 세션을 만든다(비밀번호 변경·탈퇴와 겹친 로그인 차단).
- Refresh 갱신은 회원→세션 순서 잠금 후 해시·만료·폐기 검사 및 회전. 기존 토큰 원문/해시는 재사용 불가. 이전 토큰 계보 기반 재사용 탐지 기능은 현재 범위 밖.
- 비밀번호 변경·재설정은 회원→토큰/세션 잠금, 해시 변경·토큰 소비·전체 세션 폐기를 원자적으로 수행한다. 토큰은 한 번만 소비 가능하다.
- 소셜 로그인과 정지·해제는 추가 기능이다. 미구현 시 필수 기능이 이들 API에 의존하지 않는다.

## 이용 정지·해제

- 회원 행 잠금 후 역할·현재 상태를 검사하고 상태 변경과 이력 기록을 한 트랜잭션으로 처리한다. 대여와 대기열 처리도 같은 회원 행을 먼저 잠그므로 정지가 커밋된 뒤에는 새 대여가 생기지 않는다. 정지보다 먼저 커밋된 대여는 유지한다.
- 로그인 세션은 폐기하지 않는다. WAITING 대기열도 바꾸지 않으며, 작업자가 처리할 때 FAILED(`MEMBER_NOT_RENTABLE`)로 끝낸다.

## 시각 오픈 대기열 — 도전 필수 개발

- 접수는 회원→실물 잠금, 오픈 시각·자격 재검증, WAITING 존재 시 기존 결과 반환. 실물 잠금 안에서 id를 할당하여 서버 접수 순번 정의.
- 작업자는 물품별 최소 WAITING 후보를 비잠금 조회한 다음 회원→실물→대여→신청→대기열 순서로 잠근다. 잠금 후 여전히 최소 WAITING인지 재확인하며 바뀌면 아무것도 쓰지 않고 끝낸 뒤 다시 선택한다. 대기열을 먼저 잠근 채 회원을 기다리지 않는다. 대여·신청 행은 읽기만 하므로 따로 잠그지 않는다. 이 행을 바꾸는 쪽이 모두 같은 회원 행을 먼저 잠그기 때문이다.
- 1인 1개: 접수와 처리에서 회원을 잠근 뒤, 대기열로 빌린 미종료 대여(rental_queue.rental_id로 연결된 rentals)가 있는지 검사한다.
- 후보가 연체·정지·탈퇴이면 FAILED 처리 후 다음 후보. 성공 후보는 대여와 SUCCEEDED를 원자적으로 확정한다.
- 성공한 트랜잭션에서 같은 실물의 남은 WAITING을 FAILED(ITEM_ALREADY_RENTED)로 종료한다. 실물 잠금이 새 접수와 경합을 차단한다. 반환 뒤 재대여까지 오래된 대기 요청이 살아남지 않게 한다. 이때 작업자는 기본 키로, 탈퇴는 회원 인덱스로 행을 찾는다. 상태 인덱스로 찾으면 다른 물품·회원의 접수까지 훑으며 잠가 교착이 날 수 있다.
- 작업자 재시작은 WAITING을 재처리한다. SUCCEEDED에는 rental_id UNIQUE가 있고 대여 active_item_id도 UNIQUE이므로 결과 중복을 방지한다.
- available_from이 있는 물품은 계속 대기열 경로를 사용하되 반납 후 새 요청은 새로운 접수로 처리한다. 과거 요청의 다음 대여 예약은 없다.
- 부하 테스트: 오픈 전 거절, 오픈 후 실물 1개·100개 요청 성공 1건, 작업자 장애 재처리, 정지/탈퇴 경합, 처리 순서·결과 조회, 반납 후 과거 대기 미실행.

## 배치 및 집계 — 도전 필수 개발

- Spring Batch 실행/재시작 메타데이터는 채택한 Spring Batch 버전의 공식 MySQL 스키마를 사용한다. BATCH_* 스키마는 애플리케이션 라이브러리 버전과 함께 관리하며 임의 재작성하지 않는다.
- ADM-12: 고정 snapshot_at JobParameter. 동일 실행의 재시작은 기준시각을 유지한다. 한 읽기 스냅샷에서 산출하고 해당 기준시각의 기존 행 삭제+INSERT를 원자적으로 교체한다. 모든 실행 요청은 `RentalAttentionJobRunner`를 거친다.
  - `run(cutoff)`는 UTC 마이크로초 기준시각으로 최초 집계한다. 이미 성공한 요청은 해당 실행 기록만 반환한다.
  - `regenerate(completedExecutionId)`는 이 Job의 완료된 실행 ID를 추가 식별자 `sourceExecutionId`로 사용한다. 같은 기준시각에 현재 설정된 임박 기간으로 새 JobInstance를 한 번 실행한다. 같은 ID를 다시 전달하면 성공한 재집계를 반복하지 않는다. 추가 교체가 필요하면 직전 재집계의 성공 ID를 전달한다.
  - FAILED 또는 STOPPED일 때는 실패한 호출과 동일한 메서드와 인자를 다시 사용한다. 동일 JobInstance에서 원래 기준시각과 임박 기간으로 새 JobExecution을 시작한다. 일반 실행의 반환값은 해당 요청의 기록이므로 최신 성공 회차 조회에 사용하지 않는다.
  - JobRepository가 동일 JobInstance를 식별한다. 다른 JobInstance 간 충돌도 막기 위해 MySQL GET_LOCK을 기준시각별로 획득한다. 잠금이 사용 중이면 대기 없이 JobExecutionAlreadyRunningException으로 거절한다. 동기 JobOperator 종료까지 풀 연결 하나를 잠금 전용으로 유지하고 같은 연결에서 해제한다. 실행 중 상태가 남은 경우 자동으로 덮어쓰지 않는다.
- ADM-13: stat_date JobParameter, 한국 날짜 UTC 경계. 한 읽기 스냅샷에서 rented_at 시작 수·returned_at 완료 수·완료 중 return_effective_at>due_at 수를 계산하고 날짜 PK에 대입 UPSERT한다. 덧셈 누적 금지. 날짜별 동시 실행은 Batch JobInstance 유일성으로 차단한다.
- 스냅샷 기준시각과 현재 화면의 실시간 시각은 구분한다. 오래된 연체 목록으로 신규 대여를 차단하지 않는다. 같은 업무 필터를 재사용한다.
- 기본 스케줄 제안은 ADM-12 한국 09시/임박 24시간, ADM-13 전일 마감 후 매일 실행이다. 운영 설정으로 변경 가능하다.

## 파일·삭제

- UUID 상대 키·실제 이미지 검증·JPG/PNG·장당 5,242,880바이트·물품당 5장. 경로를 normalize 후 업로드 루트 내부인지 확인한다. 파일명 입력으로 서버 경로를 지정할 수 없다.
- DB 사진 슬롯 UNIQUE로 동시 업로드 최대 5장을 보장한다. 임시 파일 연결 실패 시 정리, 교체 파일은 커밋 후 삭제한다.
- 미대여 실물 삭제는 WAITING 여부 검사 → 종료 대기열·사진 메타·관리 이력 정리 → 실물 삭제. FK RESTRICT를 임의 해제하지 않는다.
- 영속 업로드 볼륨과 DB를 함께 백업·복구하고 파일 없는 메타/메타 없는 파일을 점검한다.

## 실제 MySQL 인수 검증

빈 DB DDL 적용, 동시 대여 20건, 신청 중복, 완료/취소·분실 경합, 과거 신청으로 새 대여 종료 방지, 탈퇴/대여 경합, 토큰 동시 소비, 6장 업로드, 7일 경계, 기한 내/동일/직후 신청, 기한 내 신청 취소 후 재연체, 정상/수리 회수, LOST 미종료 유지, 대기열 장애 재처리, 배치 동일 날짜 재실행을 실제 MySQL에서 확인한다. 로컬 환경에는 MySQL/Docker가 없어 이 통합 테스트를 실행 완료했다고 표시하지 않는다.
