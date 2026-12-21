# 관리자 회원 조회·이용 정지 API

[이슈 #23](https://github.com/khanna01/BILIM/issues/23) | 목록 형식과 대여 목록은 [관리자 조회 API](ADMIN.md)를 참고합니다.

ADMIN 권한의 `Authorization: Bearer <accessToken>`이 필요합니다. 시각은 UTC 기준이며 오프셋 없는 ISO 8601 형식입니다.

## 회원 목록·검색

```http
GET /api/v1/admin/members?keyword=김&status=ACTIVE&page=1&size=20
```

| 요청 값 (모두 선택) | 설명 |
|---|---|
| `keyword` | 이름이나 이메일에 포함된 글자 |
| `status` | `ACTIVE` 이용 중, `SUSPENDED` 이용 정지, `WITHDRAWN` 탈퇴. 생략하면 전체 |
| `page`, `size` | [목록 공통 형식](ADMIN.md#목록-공통-형식-c17-제안) |

최근 가입한 회원이 먼저 나옵니다. 관리자 계정과 탈퇴 회원도 포함합니다.

```json
{
  "items": [{
    "id": 7, "email": "member@example.com", "name": "김회원", "role": "MEMBER", "status": "ACTIVE",
    "createdAt": "2026-12-10T01:00:00", "withdrawnAt": null,
    "unreturnedRentalCount": 3, "overdueRentalCount": 1
  }],
  "page": 1, "size": 20, "total": 1
}
```

- `unreturnedRentalCount`는 관리자 확인이 끝나지 않은 대여 수이며 반납 대기와 연체를 포함합니다.
- `overdueRentalCount`는 그중 현재 연체 수입니다. 신규 대여 제한과 같은 SQL 조건(`currentOverdue`)으로 셉니다. 두 수를 더하지 않습니다.

## 회원 상세

```http
GET /api/v1/admin/members/{memberId}
```

응답은 목록의 항목 하나에 `statusHistory`를 더한 형식입니다.

```json
{
  "id": 7, "email": "member@example.com", "name": "김회원", "role": "MEMBER", "status": "SUSPENDED",
  "createdAt": "2026-12-10T01:00:00", "withdrawnAt": null,
  "unreturnedRentalCount": 3, "overdueRentalCount": 1,
  "statusHistory": [{
    "id": 12, "fromStatus": "ACTIVE", "toStatus": "SUSPENDED", "reason": "물품 반복 훼손",
    "actorName": "관리자", "createdAt": "2026-12-20T14:30:00.123456"
  }]
}
```

`statusHistory`는 이용 정지·해제와 탈퇴 이력이며 최근 것이 먼저 나옵니다. 없으면 빈 배열입니다. `actorName`은 처리한 사람의 이름이고, 탈퇴는 본인입니다. `reason`은 관리자 내부 사유라 회원용 API에는 넣지 않습니다.

상세 화면의 대여 목록은 관리자 대여 목록 API로 조회합니다.

| 영역 | 요청 |
|---|---|
| 현재 대여 | `GET /api/v1/admin/rentals?memberId=7&progress=UNRETURNED` |
| 과거 이력 | `GET /api/v1/admin/rentals?memberId=7&progress=RETURNED` |

## 이용 정지·해제

```http
PATCH /api/v1/admin/members/{memberId}/status
```

```json
{"status": "SUSPENDED", "reason": "물품 반복 훼손"}
```

| 요청 값 | 설명 |
|---|---|
| `status` | `SUSPENDED` 정지, `ACTIVE` 해제. `WITHDRAWN`은 400 |
| `reason` | 정지와 해제 모두 필수. 공백만은 불가, 최대 1000자. 앞뒤 공백은 지움 |

성공하면 200과 바뀐 회원 상세를 돌려줍니다.

- 정지된 회원은 새로 대여하거나 시각 오픈 물품에 접수할 수 없습니다(403 `MEMBER_NOT_RENTABLE`). 로그인·조회·반납 신청은 그대로 할 수 있고, 로그인 세션도 끊지 않습니다.
- 이미 시작한 대여는 그대로 유지됩니다. 대기열에서 기다리던 접수는 처리 차례에 정지 중이면 `MEMBER_NOT_RENTABLE`로 실패합니다.
- 연체가 풀려도 정지는 자동으로 풀리지 않습니다.
- 다음은 409 `MEMBER_STATUS_NOT_CHANGEABLE`로 거절합니다: 이미 그 상태인 회원, 탈퇴한 회원, 관리자 계정(자기 자신 포함).

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 페이지 범위, 숫자·상태 값 오류, 사유 누락·길이 초과 |
| 401 | [인증 오류](AUTH.md#6-오류-처리) | 토큰 누락·만료 |
| 403 | `FORBIDDEN` | 관리자가 아닌 회원 |
| 404 | `MEMBER_NOT_FOUND` | 없는 회원 |
| 409 | `MEMBER_STATUS_NOT_CHANGEABLE` | 이용 상태를 바꿀 수 없는 회원 |
