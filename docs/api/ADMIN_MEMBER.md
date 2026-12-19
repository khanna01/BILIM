# 관리자 회원 조회 API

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

응답은 목록의 항목 하나와 같은 형식입니다. 상세 화면의 대여 목록은 관리자 대여 목록 API로 조회합니다.

| 영역 | 요청 |
|---|---|
| 현재 대여 | `GET /api/v1/admin/rentals?memberId=7&progress=UNRETURNED` |
| 과거 이력 | `GET /api/v1/admin/rentals?memberId=7&progress=RETURNED` |

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 페이지 범위, 숫자·상태 값 오류 |
| 401 | [인증 오류](AUTH.md#5-오류-처리) | 토큰 누락·만료 |
| 403 | `FORBIDDEN` | 관리자가 아닌 회원 |
| 404 | `MEMBER_NOT_FOUND` | 없는 회원 |
