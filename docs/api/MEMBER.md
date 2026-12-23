# 회원가입·내 정보 API

[이슈 #23](https://github.com/khanna01/BILIM/issues/23) | [인증](AUTH.md) | [접근 제어](ACCESS_CONTROL.md)

회원가입과 사진 파일 조회는 공개 경로입니다. 그 밖의 요청에는 `Authorization: Bearer <accessToken>`이 필요합니다. 대상 회원은 토큰에서 확인합니다. 시각은 UTC 기준이며 오프셋 없는 ISO 8601 형식입니다.

| 작업 | 요청 | 성공 |
|---|---|---|
| 회원가입 (로그인 없이) | `POST /api/v1/members` | 201 |
| 내 정보 조회 | `GET /api/v1/members/me` | 200 |
| 이름 수정 | `PATCH /api/v1/members/me` | 200 |
| 프로필 사진 올리기·바꾸기 | `PUT /api/v1/members/me/profile-image` | 200 |
| 프로필 사진 지우기 | `DELETE /api/v1/members/me/profile-image` | 200 |
| 프로필 사진 파일 (로그인 없이) | `GET /api/v1/profile-images/{파일 이름}` | 200 |
| 비밀번호 변경 | `PUT /api/v1/members/me/password` | 204, 본문 없음 |
| 회원 탈퇴 | `POST /api/v1/members/me/withdrawal` | 204, 본문 없음 |
| 구글로 확인하고 탈퇴 | `POST /api/v1/members/me/withdrawal/google` | 204, 본문 없음 |

## 회원가입

`POST /api/v1/members`에 다음 세 값을 JSON으로 보냅니다. 비밀번호 자리에는 본인이 새로 정한 값을 넣습니다.

```json
{"name":"김빌림","email":"Member@example.com","password":"<PASSWORD>"}
```

| 필수 필드 | 조건 |
|---|---|
| `name` | 공백만으로 입력할 수 없고 최대 100자 |
| `email` | 양끝 공백을 제거하고 소문자로 변환한 뒤 이메일 형식과 최대 254자 검사 |
| `password` | 8~20자. 공백을 제외한 영문·숫자·ASCII 특수문자 허용 |

일반 회원으로 등록하면 **201 Created**와 함께 아래 세 필드만 반환합니다. 토큰은 [로그인](AUTH.md)에서 받습니다.

```json
{"id":7,"name":"김빌림","email":"member@example.com"}
```

필수값이 없거나 형식이 틀리면 400 `INVALID_INPUT`입니다. 같은 이메일로 가입한 계정이 있으면 409 `DUPLICATE_EMAIL`입니다. 동시에 같은 이메일이 들어와도 DB 유일성 제약에 걸린 요청에 같은 오류를 반환합니다.

## 내 정보 조회

```json
{
  "id": 7, "email": "member@example.com", "name": "김빌림", "role": "MEMBER", "status": "ACTIVE",
  "overdue": false, "hasPassword": true,
  "profileImageUrl": "/api/v1/profile-images/5f0c6f0e-6a53-4c0e-9d0b-0f2f7f1f3a11.jpg", "createdAt": "2026-12-19T04:27:33.926639"
}
```

`overdue`는 지금 연체 중인 대여가 있는지를 나타내며, 즉시 대여를 막을 때와 같은 쿼리로 판정합니다. 기한 안에 반납을 신청했다면 관리자 확인이 늦어도 `false`입니다. 화면은 `overdue`가 `true`이거나 `status`가 `SUSPENDED`이면 대여 제한을 안내합니다. `hasPassword`가 `false`이면 구글로 가입하고 비밀번호를 만들지 않은 회원입니다. 화면은 비밀번호 변경 버튼을 숨기고 탈퇴할 때 구글로 확인합니다. 사진이 없으면 `profileImageUrl`은 `null`입니다.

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

## 프로필 사진

`multipart/form-data`의 `file`에 사진 한 장을 담아 보냅니다. 이미 사진이 있으면 새 사진으로 바뀝니다. 지우기는 사진이 없어도 성공합니다. 두 요청 모두 응답은 내 정보 조회와 같습니다.

- JPG·PNG만 받으며 용량과 화소 수 제한은 [물품 사진](ITEM.md)과 같습니다. 촬영 위치 같은 정보(EXIF)를 지운 새 파일로 저장합니다.
- 사진 주소는 바꿀 때마다 새로 만듭니다. 바꾸거나 지우거나 탈퇴하면 이전 파일을 지우므로 옛 주소는 404입니다.
- `<img>`는 토큰을 보낼 수 없어 사진 파일은 로그인 없이 열립니다. 파일 이름은 추측할 수 없는 UUID입니다. 물품 사진 주소로는 프로필 사진이, 프로필 사진 주소로는 물품 사진이 열리지 않습니다.
- 응답의 `Cache-Control`은 `private`입니다. 중간의 Cloudflare가 보관하지 않아 지운 사진이 거기 남지 않습니다. 이미 사진을 본 브라우저에는 최대 7일 남을 수 있습니다.
- 이름 수정과 요청이 다르므로 한쪽만 성공할 수 있습니다. 화면은 사진 → 이름 순서로 보내고, 실패하면 무엇이 저장됐는지 알립니다.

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

탈퇴 창은 `hasPassword`로 본인 확인 방법을 정합니다. 이 값은 비밀번호 보유 여부만 알려 줍니다.

| 가입 후 현재 상태 | 탈퇴 화면과 요청 |
|---|---|
| 이메일 가입 또는 구글 가입 뒤 비밀번호 생성 | 비밀번호 입력 → `POST /api/v1/members/me/withdrawal` |
| 구글 가입 후 비밀번호 없음 | 구글 재인증 → `POST /api/v1/members/me/withdrawal/google`에 `{"credential":"<구글이 준 ID 토큰>"}` 전송 |

구글 가입 후 비밀번호를 만들어도 구글 연결은 남습니다. 서버의 구글 탈퇴 경로는 연결된 계정 번호로 본인을 확인합니다. 다른 구글 계정이면 `GOOGLE_ACCOUNT_MISMATCH`입니다. 두 요청 모두 다음 규칙을 적용합니다.

- 관리자의 반납 확인이 끝나지 않은 대여가 있으면 409 `UNRETURNED_RENTAL_EXISTS`로 거절합니다. 반납 신청 대기 중이거나 분실 처리된 대여도 해당합니다.
- 이용 정지 회원도 탈퇴할 수 있습니다. 관리자는 403으로 거절합니다.
- 성공하면 모든 로그인 세션과 비밀번호 재설정 토큰, 대기 중인 대여 요청을 무효화합니다. 클라이언트는 저장한 토큰 두 개를 지웁니다.
- 프로필 사진은 파일까지 지웁니다. 다른 회원 정보와 대여·반납 이력은 남습니다. 같은 이메일로 다시 가입할 수 없으므로 화면에서 미리 안내합니다.

## 오류

| HTTP | code | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락, 길이나 형식 오류 |
| 400 | `INVALID_ITEM_IMAGE` | JPG·PNG가 아니거나 화소 수가 넘는 사진 |
| 413 | `ITEM_IMAGE_TOO_LARGE` | 용량 제한을 넘는 사진 |
| 404 | `ITEM_IMAGE_NOT_FOUND` | 없는 사진 주소 |
| 400 | `PASSWORD_MISMATCH` | 현재 비밀번호 불일치. 로그인은 유지되므로 토큰을 지우거나 갱신하지 않습니다. |
| 400 | `GOOGLE_ACCOUNT_MISMATCH` | 가입할 때 쓴 구글 계정이 아닙니다. 탈퇴 창에서 다시 고르게 합니다. |
| 401 | `INVALID_GOOGLE_TOKEN` | 구글 토큰이 틀렸거나 만료됐습니다. 빌림의 로그인은 유지되므로 토큰을 지우거나 갱신하지 않습니다. |
| 502·503 | `GOOGLE_UNAVAILABLE`·`GOOGLE_NOT_CONFIGURED` | 구글에 연결하지 못했거나 서버에 앱 ID가 없습니다. |
| 401 | [인증 오류](AUTH.md#7-오류-처리) | 토큰 누락·만료, 폐기된 세션, 탈퇴 회원 |
| 403 | `FORBIDDEN` | 관리자 계정의 탈퇴 |
| 409 | `UNRETURNED_RENTAL_EXISTS` | 반납이 끝나지 않은 대여가 있음 |
