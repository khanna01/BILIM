# 내 정보 API

[이슈 #23](https://github.com/khanna01/BILIM/issues/23) | [인증](AUTH.md) | [접근 제어](ACCESS_CONTROL.md)

회원과 관리자 모두 사용하며 `Authorization: Bearer <accessToken>`이 필요합니다. 대상 회원은 항상 토큰에서 확인합니다. 시각은 UTC 기준이며 오프셋 없는 ISO 8601 형식입니다.

| 작업 | 요청 | 성공 |
|---|---|---|
| 내 정보 조회 | `GET /api/v1/members/me` | 200 |
| 이름 수정 | `PATCH /api/v1/members/me` | 200 |
| 비밀번호 변경 | `PUT /api/v1/members/me/password` | 204, 본문 없음 |

## 내 정보 조회

```json
{
  "id": 7, "email": "member@example.com", "name": "김빌림", "role": "MEMBER", "status": "ACTIVE",
  "overdue": false, "createdAt": "2026-12-19T04:27:33.926639"
}
```

`overdue`는 지금 연체 중인 대여가 있는지를 나타내며, 즉시 대여를 막을 때와 같은 쿼리로 판정합니다. 기한 안에 반납을 신청했다면 관리자 확인이 늦어도 `false`입니다. 화면은 `overdue`가 `true`이거나 `status`가 `SUSPENDED`이면 대여 제한을 안내합니다.

## 이름 수정

| 항목 | 수정 |
|---|---|
| `name` | 가능. 필수, 공백만은 불가, 최대 100자 |
| `email` | 불가. 로그인 식별자 |
| `role`, `status` | 불가 |

```json
{"name": "새이름"}
```

응답은 내 정보 조회와 같습니다. 수정할 수 없는 항목을 함께 보내면 무시합니다.

## 비밀번호 변경

```json
{"currentPassword": "<현재 비밀번호>", "newPassword": "<새 비밀번호>"}
```

새 비밀번호 규칙은 회원가입과 같습니다(8~20자, 공백을 제외한 영문·숫자·ASCII 특수문자).

성공하면 **지금 쓰는 기기를 포함한 모든 로그인 세션을 폐기합니다.** 클라이언트는 저장한 토큰 두 개를 지우고 로그인 화면으로 이동합니다.

## 오류

| HTTP | code | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락, 길이나 형식 오류 |
| 400 | `PASSWORD_MISMATCH` | 현재 비밀번호 불일치. 로그인은 유지되므로 토큰을 지우거나 갱신하지 않습니다. |
| 401 | [인증 오류](AUTH.md#5-오류-처리) | 토큰 누락·만료, 폐기된 세션, 탈퇴 회원 |
