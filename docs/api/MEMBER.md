# 내 정보 API

[이슈 #23](https://github.com/khanna01/BILIM/issues/23) | [인증](AUTH.md) | [접근 제어](ACCESS_CONTROL.md)

회원과 관리자 모두 사용하며 `Authorization: Bearer <accessToken>`이 필요합니다. 대상 회원은 항상 토큰에서 확인합니다. 시각은 UTC 기준이며 오프셋 없는 ISO 8601 형식입니다.

| 작업 | 요청 | 성공 |
|---|---|---|
| 내 정보 조회 | `GET /api/v1/members/me` | 200 |
| 이름 수정 | `PATCH /api/v1/members/me` | 200 |
| 비밀번호 변경 | `PUT /api/v1/members/me/password` | 204, 본문 없음 |
| 회원 탈퇴 | `POST /api/v1/members/me/withdrawal` | 204, 본문 없음 |
| 구글로 확인하고 탈퇴 | `POST /api/v1/members/me/withdrawal/google` | 204, 본문 없음 |

## 내 정보 조회

```json
{
  "id": 7, "email": "member@example.com", "name": "김빌림", "role": "MEMBER", "status": "ACTIVE",
  "overdue": false, "hasPassword": true, "createdAt": "2026-12-19T04:27:33.926639"
}
```

`overdue`는 지금 연체 중인 대여가 있는지를 나타내며, 즉시 대여를 막을 때와 같은 쿼리로 판정합니다. 기한 안에 반납을 신청했다면 관리자 확인이 늦어도 `false`입니다. 화면은 `overdue`가 `true`이거나 `status`가 `SUSPENDED`이면 대여 제한을 안내합니다. `hasPassword`가 `false`이면 구글로 가입하고 비밀번호를 만들지 않은 회원입니다. 화면은 비밀번호 변경 버튼을 숨기고 탈퇴할 때 구글로 확인합니다.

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

## 회원 탈퇴

```json
{"password": "<현재 비밀번호>"}
```

구글로 가입한 회원은 `/withdrawal/google`에 `{"credential": "<구글이 준 ID 토큰>"}`을 보냅니다. 가입할 때 쓴 구글 계정이 아니면 `GOOGLE_ACCOUNT_MISMATCH`입니다. 아래 규칙은 두 요청이 같습니다.

- 관리자의 반납 확인이 끝나지 않은 대여가 있으면 409 `UNRETURNED_RENTAL_EXISTS`로 거절합니다. 반납 신청 대기 중이거나 분실 처리된 대여도 해당합니다.
- 이용 정지 회원도 탈퇴할 수 있습니다. 관리자는 403으로 거절합니다.
- 성공하면 모든 로그인 세션과 비밀번호 재설정 토큰, 대기 중인 대여 요청을 무효화합니다. 클라이언트는 저장한 토큰 두 개를 지웁니다.
- 회원 정보와 대여·반납 이력은 남습니다. 같은 이메일로 다시 가입할 수 없으므로 화면에서 미리 안내합니다.

## 오류

| HTTP | code | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락, 길이나 형식 오류 |
| 400 | `PASSWORD_MISMATCH` | 현재 비밀번호 불일치. 로그인은 유지되므로 토큰을 지우거나 갱신하지 않습니다. |
| 400 | `GOOGLE_ACCOUNT_MISMATCH` | 가입할 때 쓴 구글 계정이 아닙니다. 탈퇴 창에서 다시 고르게 합니다. |
| 401 | `INVALID_GOOGLE_TOKEN` | 구글 토큰이 틀렸거나 만료됐습니다. 빌림의 로그인은 유지되므로 토큰을 지우거나 갱신하지 않습니다. |
| 502·503 | `GOOGLE_UNAVAILABLE`·`GOOGLE_NOT_CONFIGURED` | 구글에 연결하지 못했거나 서버에 앱 ID가 없습니다. |
| 401 | [인증 오류](AUTH.md#7-오류-처리) | 토큰 누락·만료, 폐기된 세션, 탈퇴 회원 |
| 403 | `FORBIDDEN` | 관리자 계정의 탈퇴 |
| 409 | `UNRETURNED_RENTAL_EXISTS` | 반납이 끝나지 않은 대여가 있음 |
