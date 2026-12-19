# 4.4 내 대여·연체 판정 구현 가이드

[WBS·간트 차트](https://app.notion.com/p/432157a57f6f8114b401f857d1a3857a) 기준 12/17, 한나(잠정), 0.5일, 선행 4.1.
[요구사항 정의서](https://app.notion.com/p/431157a57f6f81f3959cc46e9c640ae8)의 RNT-04, RNT-17, MEM-08, NFR-09를 적용한다. 아래 목록 API 경로와 필드명은 구현 제안이다.

## 1. 회원 목록 API 계약 정하기

회원 토큰으로 `GET /api/v1/rentals?tab=CURRENT` 또는 `?tab=COMPLETED`를 호출한다. 기본 탭은 CURRENT로 두고 잘못된 값은 400으로 처리한다. 요청에서 회원 ID를 받지 않는다. 아래는 늦게 신청한 대여 한 건의 예시다.

```json
{
  "summary": { "activeCount": 1, "pendingCount": 1, "overdueCount": 1 },
  "rentals": [{
    "rentalId": 42, "itemId": 3, "itemName": "빔프로젝터", "managementCode": "P-03",
    "rentedAt": "2026-12-15T03:00:00Z", "dueAt": "2026-12-17T03:00:00Z",
    "pendingRequestedAt": "2026-12-17T03:10:00Z",
    "returnEffectiveAt": null, "returnedAt": null,
    "overdue": true, "overdueSeconds": 600, "lateReturn": false
  }]
}
```

두 탭의 요약은 본인의 전체 미종료 건 기준이다. 대기와 연체는 겹칠 수 있으므로 세 숫자를 더하지 않는다. 목록이 비어도 배열을 내려준다. 상세와 반납은 [기존 API](RENTAL.md)에 rentalId를 전달한다.

## 2. 조회부터 구현하기

1. `RentalMapper.java`와 `RentalMapper.xml`에 회원별 목록과 요약 조회를 추가한다. 두 쿼리 모두 `r.member_id = #{memberId}`로 제한한다. 물품명·관리번호는 대여 당시 스냅샷을 쓴다.
2. 아래 조인으로 현재 유효한 신청만 붙인다. 상태 조건은 ON에 둬야 신청이 없는 대여도 조회된다. CURRENT는 returned_at IS NULL, COMPLETED는 IS NOT NULL로 구분한다. 요약은 탭 필터를 적용하지 않고 COUNT와 CASE로 계산한다.

```sql
FROM rentals r
LEFT JOIN return_requests rr
  ON rr.rental_id = r.id AND rr.status = 'PENDING'
WHERE r.member_id = #{memberId}
```

3. `RentalQueryService`의 읽기 전용 트랜잭션에서 서버 UTC 현재 시각을 한 번 구해 목록과 요약에 동일하게 전달한다. 기존 상세의 findHistory를 목록 행마다 호출하지 않는다.
4. `RentalController`에 GET을 추가하고 인증 주체의 memberId를 넘긴다. 목록 전용 DTO를 만들고 기존 상세와 시간 필드의 의미를 맞춘다. UTC LocalDateTime은 UTC 오프셋을 명시해 직렬화하고 화면에서 Asia/Seoul로 변환한다. 신청·취소·관리자 처리 시각은 상세 이력에서 구분한다.

## 3. 판정 규칙 적용하기

- 미종료의 비교 시각은 `COALESCE(rr.requested_at, #{now})`이다. 비교 시각이 due_at보다 클 때만 현재 연체다. 초과 초는 두 시각의 차이를 쓰고 음수는 0으로 제한한다. 연체 여부 자체는 원본 시각으로 비교한다.
- 완료 건은 현재 연체에서 제외한다. 지연 반납은 `return_effective_at > due_at`으로 계산한다. returned_at은 관리자 완료 시각이다.
- 기존 `RentalValidator.validateOverdue`와 `RentalMapper.existsOverdueRental`이 신규 대여를 차단한다. 목록·요약과 판정이 일치하는지 같은 데이터로 검증한다. 조회·반납에 신규 대여 검증을 적용하지 않는다. 연체 해소 시 회원 정지 상태를 변경하지 않는다.
- PENDING은 미종료다. 재대여·탈퇴 제한을 유지하고 관리자 대기 시간은 초과 시간에 더하지 않는다.

## 4. 완료 조건 테스트하기

기한이 12시이고 현재가 13시일 때 아래 결과를 확인한다. 시각은 모두 같은 날짜와 시간대다.

| 상황 | 탭 | 대기 | 현재 연체 | 확인할 값 |
|---|---|---|---|---|
| 신청 없음 | 현재 | X | O | 초과 60분 |
| 11:59 또는 12:00 신청 | 현재 | O | X | 초과 0분 |
| 12:01 신청 | 현재 | O | O | 초과 1분 유지 |
| 기존 신청 취소·반려, 재신청 없음 | 현재 | X | O | 초과 60분 |
| 12:00 신청, 13:00 완료 | 완료 | X | X | 정상 반납 |
| 12:01 신청, 13:00 완료 | 완료 | X | X | 지연 반납 1분 |

- 컨트롤러 테스트에서 미인증 401, 관리자 403은 보안 필터를 포함해 확인한다. 회원 A의 목록과 요약에 회원 B의 기록이 섞이지 않는지 검증한다.
- 전용 MySQL 테스트에서 기한과 현재 시각이 같고 신청이 없는 경우, 빈 목록, 완료 탭에서도 유지되는 요약, 마지막 연체 해소 후 신규 대여 가능 여부와 별도 정지 유지를 확인한다.
- 화면에서 03:00Z가 한국 시간 12:00으로 보이는지 확인한다. 4.3 대여 성공 응답의 rentalId로 상세 조회와 반납 신청까지 연결한다.
