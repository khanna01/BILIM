# 인증 API 연동 가이드

이메일 [회원가입](MEMBER.md#회원가입)은 로그인과 별도입니다. 가입 성공 시 회원 정보 세 필드를 받고 로그인할 때 토큰을 받습니다.

[백엔드 역할별 접근 제어와 소유권 검사](ACCESS_CONTROL.md)

> 아래 토큰 유효기간과 전달·갱신 정책은 2026-12-24 발표 시점까지 적용한 값입니다. 바꿀 때는 서버 설정과 [로그인 세션 명세](../domain/DOMAIN_SPEC.md#로그인-세션loginsession), 이 문서를 함께 갱신합니다.

| 작업 | 요청 | Authorization 헤더 | 성공 응답 |
|---|---|---|---|
| 로그인 | `POST /api/v1/auth/login` | 생략 | 200, 토큰 두 개 |
| 구글 로그인의 앱 ID | `GET /api/v1/auth/google` | **제외** | 200, `clientId` |
| 구글 로그인 | `POST /api/v1/auth/google` | **제외** | 200, 토큰 두 개 |
| 토큰 갱신 | `POST /api/v1/auth/refresh` | **제외** | 200, 토큰 두 개 |
| 현재 세션 로그아웃 | `POST /api/v1/auth/logout` | Bearer 필수 | 204, 본문 없음 |
| 비밀번호 재설정 메일 요청 | `POST /api/v1/auth/password-reset/request` | **제외** | 202, 본문 없음 |
| 비밀번호 재설정 | `POST /api/v1/auth/password-reset/confirm` | **제외** | 204, 본문 없음 |

로그인과 갱신은 JSON 본문으로 요청하고 응답합니다. 인증 쿠키는 사용하지 않습니다. 아래 예시의 꺾쇠괄호 안에는 실제 요청에 사용할 값을 넣습니다.

## 1. 로그인

```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "email": "member@example.com",
  "password": "<비밀번호>"
}
```

로그인할 때마다 별도 세션을 생성합니다. 같은 계정으로 다른 기기에서 로그인해도 기존 세션은 유지됩니다.

로그인과 갱신이 성공하면 다음 형식으로 두 토큰을 받습니다.

```json
{
  "accessToken": "<발급된 JWT>",
  "refreshToken": "<발급된 랜덤 문자열>"
}
```

| 토큰 | 유효기간 | 서버 환경변수(분) |
|---|---|---|
| Access Token | 발급 후 15분 | `JWT_ACCESS_EXPMIN=15` |
| Refresh Token | 최초 로그인 후 7일 | `JWT_REFRESH_EXPMIN=10080` |

서버는 [환경변수 예시](../../backend/.env.example)의 분 단위 값을 읽습니다. Refresh Token은 SHA-256 해시만 DB에 저장합니다. 비밀번호와 토큰 원문은 로그나 오류 보고서에 남기지 않습니다.

## 2. 보호된 API 호출

요청 헤더에 Access Token을 넣습니다.

```http
Authorization: Bearer <accessToken>
```

서버는 JWT 서명과 만료 시각, 세션 소유자와 유효 상태, 회원의 현재 상태를 확인합니다. 세션이 만료되거나 폐기되면 JWT에 유효시간이 남아 있어도 요청을 거절합니다.

## 3. 토큰 갱신

보호된 API가 `401 EXPIRED_ACCESS_TOKEN`을 반환하면 아래 요청을 보냅니다. **공통 요청 설정에서 자동으로 붙이는 Authorization 헤더도 제거하세요.** 만료된 Access Token을 함께 보내면 JWT 필터에서 401을 반환하므로 갱신이 진행되지 않습니다.

```http
POST /api/v1/auth/refresh
Content-Type: application/json

{
  "refreshToken": "<현재 Refresh Token>"
}
```

1. 같은 세션에서 여러 요청이 동시에 만료 오류를 받아도 갱신 요청은 한 번만 보냅니다. 나머지 요청은 그 결과를 기다립니다.
2. 성공하면 응답의 두 토큰을 함께 저장하고, 새 Access Token으로 원래 요청을 한 번만 재시도합니다.
3. 교체된 Refresh Token은 즉시 무효화됩니다. 동일한 토큰으로 동시에 갱신하면 한 건만 성공합니다.
4. 갱신 요청 자체가 401을 반환하면 다시 갱신을 시도하지 않습니다. 아래 오류 코드에 따라 처리합니다.

갱신해도 세션 ID와 최초 만료 시각은 유지됩니다. 예를 들어 월요일 오전 9시에 로그인하고 금요일에 갱신하면 새 Refresh Token도 다음 월요일 오전 9시에 만료됩니다.

## 4. 로그아웃과 전체 세션 폐기

```http
POST /api/v1/auth/logout
Authorization: Bearer <accessToken>
```

요청 본문은 없습니다. 서버는 인증된 회원의 현재 세션만 폐기합니다. 성공하면 `204 No Content`를 반환하므로 JSON을 파싱하지 말고 해당 세션의 토큰 두 개를 클라이언트에서 제거합니다. 다른 기기의 세션은 유지됩니다.

비밀번호 변경·재설정·회원 탈퇴 시에는 해당 회원의 모든 세션을 폐기하는 정책입니다. 백엔드에서 각 기능을 구현할 때 같은 트랜잭션 안에서 `LoginSessionService.revokeAllSessions(memberId)`를 호출합니다. [비밀번호 변경](MEMBER.md#비밀번호-변경), [탈퇴](MEMBER.md#회원-탈퇴), [재설정](#5-비밀번호-찾기)에 모두 연결되어 있습니다. 비밀번호 변경·재설정이나 탈퇴와 겹친 로그인은 세션을 만들기 전에 해시를 잠금 조회로 다시 확인하고, 그사이 바뀌었거나 탈퇴했으면 `INVALID_CREDENTIALS`로 거절합니다.

## 5. 비밀번호 찾기

로그인 화면의 「비밀번호를 잊으셨나요?」 → 이메일 입력 → 메일의 링크 → 새 비밀번호 → 로그인 순서입니다.

```http
POST /api/v1/auth/password-reset/request
Content-Type: application/json

{"email": "member@example.com"}
```

- **가입 여부를 알려 주지 않습니다.** 없는 이메일, 탈퇴 회원, 방금 보낸 회원에게도 같은 202를 줍니다. 회원을 찾고 메일을 보내는 일은 응답한 뒤에 하므로 걸린 시간도 같습니다. 화면 문구도 「가입된 이메일이라면」으로 씁니다.
- 이용 정지 회원은 로그인할 수 있으므로 비밀번호도 찾을 수 있습니다. 탈퇴 회원에게는 보내지 않습니다.
- 같은 회원에게는 1분에 한 통, 하루 5통까지 보냅니다. 서비스 전체는 하루 80통까지입니다(Resend 무료 한도가 하루 100통). 하루는 Resend와 같이 한국 시간 오전 9시에 새로 시작합니다. 횟수는 `password_reset_tokens`의 발급 시각으로 세므로 서버를 다시 켜도 이어집니다.
- 발송에 실패하면 서버 로그에 이유만 남깁니다. 받는 쪽은 1분 뒤 다시 요청합니다.

메일의 링크는 `{화면 주소}/reset-password#token=<토큰>`입니다. 화면 주소는 서버 설정(`WEB_BASE_URL`)에서만 가져오고 요청의 Host 헤더는 쓰지 않습니다. `#` 뒤는 브라우저가 서버로 보내지 않으므로 토큰이 접속 기록에 남지 않습니다.

```http
POST /api/v1/auth/password-reset/confirm
Content-Type: application/json

{"token": "<메일로 받은 토큰>", "newPassword": "<새 비밀번호>"}
```

- 새 비밀번호 규칙은 회원가입과 같습니다. 규칙에 맞지 않으면 토큰을 쓰지 않은 채 `INVALID_INPUT`을 줍니다.
- 토큰은 30분 동안 한 번만 쓸 수 있습니다. DB에는 SHA-256 해시만 저장합니다. 같은 토큰을 동시에 보내도 한 건만 성공합니다.
- 성공하면 비밀번호 저장, 토큰 사용, 남은 토큰 무효화, 모든 로그인 세션 폐기를 한 트랜잭션으로 처리합니다. 로그인한 회원이 비밀번호를 바꿔도 받아 둔 재설정 링크는 무효가 됩니다.

| 서버 환경변수 | 뜻 | 비어 있으면 |
|---|---|---|
| `RESEND_API_KEY` | 메일 발송 서비스 Resend의 키 | 비밀번호 찾기만 503 |
| `MAIL_FROM` | 보내는 주소 | 기본값 `bilim@tyup.io` |
| `WEB_BASE_URL` | 링크의 앞 주소. 배포에서는 `compose.yaml`이 `PUBLIC_ORIGIN`을 넘깁니다. | 배포에서는 비밀번호 찾기만 503. 직접 실행할 때 줄이 없으면 `http://localhost:5173` |

## 6. 구글 로그인

버튼을 누르면 구글 로그인 페이지로 이동했다가 `/login/google` 화면으로 돌아옵니다. 구글이 서명한 ID 토큰을 주소의 `#` 뒤에 붙여 주고(OpenID Connect, `response_type=id_token`), 화면이 그 값을 서버에 보냅니다. `#` 뒤는 서버로 전송되지 않아 접속 기록에 남지 않고, 화면은 읽자마자 주소에서 지웁니다.

화면(`frontend/src/utils/googleLogin.js`)은 떠나기 전에 무작위 값 `state`와 `nonce`를 이 탭에 저장하고, 돌아온 답의 값과 같은지 확인합니다. 남이 만든 주소를 눌러 남의 계정으로 로그인되는 것을 막습니다.

```http
GET /api/v1/auth/google
```

`{"clientId": "….apps.googleusercontent.com"}`을 줍니다. 서버에 설정하지 않았으면 `null`이고 화면은 버튼을 숨깁니다.

```http
POST /api/v1/auth/google
Content-Type: application/json

{"credential": "<구글이 준 ID 토큰>"}
```

응답은 [로그인](#1-로그인)과 같습니다. 그 뒤의 갱신과 로그아웃도 같습니다.

- 서버는 토큰의 서명(구글 공개 키), 발급자, 우리 앱에 준 것인지, 만료, 구글이 이메일을 확인했는지를 모두 봅니다.
- 회원은 이메일이 아니라 구글 계정 번호(`sub`)로 찾습니다. 구글에서 이메일을 바꿔도 같은 회원입니다. 처음이면 비밀번호가 없는 회원을 만듭니다.
- **같은 이메일의 계정이 이미 있으면 합치지 않습니다.** 가입할 때 이메일을 확인하지 않으므로 남이 만든 계정일 수 있습니다. `EMAIL_ALREADY_REGISTERED`로 비밀번호 로그인을 안내합니다.
- 이용 정지 회원은 로그인할 수 있고, 탈퇴 회원은 할 수 없습니다.

비밀번호가 없는 회원은 다음과 같이 다릅니다. 화면은 [내 정보](MEMBER.md#내-정보-조회)의 `hasPassword`로 구분합니다.

| 기능 | 비밀번호가 없는 회원 |
|---|---|
| 비밀번호 로그인 | `INVALID_CREDENTIALS` |
| 비밀번호 변경 | 화면에 버튼이 없습니다. 직접 부르면 `PASSWORD_MISMATCH` |
| 비밀번호 찾기 | 메일의 링크로 비밀번호를 만들 수 있습니다. 그 뒤에는 두 방법으로 모두 로그인합니다. |
| 탈퇴 | 비밀번호 대신 가입할 때 쓴 구글 계정으로 확인합니다([MEMBER.md](MEMBER.md#회원-탈퇴)). |

구글로 가입한 뒤 재설정 메일로 비밀번호를 만들면 `hasPassword=true`가 되어 탈퇴 창은 비밀번호를 요청합니다. Google 연결은 유지되므로 두 방법으로 계속 로그인할 수 있습니다. [탈퇴 화면과 요청](MEMBER.md#회원-탈퇴)

앱 ID는 [Google Cloud 콘솔](https://console.cloud.google.com/auth/clients)에서 만듭니다. Application type은 Web application이고, Authorized redirect URIs에 `http://localhost:5173/login/google`과 `https://<배포 주소>/login/google`을 넣습니다. 글자까지 같아야 하고, 다르면 구글이 `redirect_uri_mismatch` 오류를 보여 줍니다. 서버의 `GOOGLE_CLIENT_ID`에 Client ID만 넣습니다. 비밀값이 아니며 Client secret은 쓰지 않습니다. 카카오톡 같은 앱 안의 브라우저에서는 구글이 로그인을 막으므로 Chrome이나 Safari로 엽니다.

## 7. 오류 처리

응답의 `code`로 처리 방식을 구분합니다. 아래는 Access Token이 만료된 경우의 응답입니다.

```json
{
  "code": "EXPIRED_ACCESS_TOKEN",
  "message": "만료된 액세스 토큰입니다."
}
```

| HTTP | code | 권장 처리 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값, 이메일 형식, JSON 본문을 확인합니다. |
| 401 | `INVALID_CREDENTIALS` | 이메일 또는 비밀번호를 확인하도록 안내합니다. |
| 401 | `UNAUTHORIZED` | 보호된 요청에 인증 정보가 누락됐는지 확인합니다. |
| 401 | `EXPIRED_ACCESS_TOKEN` | 보호된 요청이면 갱신합니다. 갱신 요청에서 발생했다면 자동 첨부된 Authorization 헤더를 확인합니다. |
| 401 | `INVALID_ACCESS_TOKEN` | Bearer 형식을 확인하고, 토큰이 유효하지 않으면 재로그인을 안내합니다. |
| 401 | `INVALID_REFRESH_TOKEN` | 없는 토큰이거나 이미 교체된 토큰입니다. 다른 요청에서 갱신한 최신 토큰까지 지우지 않도록 주의합니다. 최신 토큰이 없으면 재로그인을 안내합니다. |
| 401 | `INVALID_SESSION` | 만료·폐기된 세션 등으로 인증을 계속할 수 없습니다. 해당 세션의 인증 정보를 지우고 재로그인을 안내합니다. |
| 400 | `INVALID_RESET_TOKEN` | 재설정 링크가 없거나, 만료됐거나, 이미 쓴 것입니다. 메일을 다시 요청하도록 안내합니다. |
| 401 | `INVALID_GOOGLE_TOKEN` | 구글 토큰이 틀렸거나 만료됐습니다. 구글 버튼을 다시 누르도록 안내합니다. |
| 400 | `GOOGLE_ACCOUNT_MISMATCH` | 탈퇴할 때 다른 구글 계정을 골랐습니다. |
| 409 | `EMAIL_ALREADY_REGISTERED` | 같은 이메일의 계정이 있습니다. 비밀번호로 로그인하도록 안내합니다. |
| 409 | `WITHDRAWN_ACCOUNT` | 탈퇴한 계정이거나 탈퇴한 이메일입니다. |
| 502 | `GOOGLE_UNAVAILABLE` | 구글의 공개 키를 받지 못했습니다. 잠시 후 다시 시도하도록 안내합니다. |
| 503 | `GOOGLE_NOT_CONFIGURED` | 서버에 앱 ID가 없습니다. |
| 429 | `PASSWORD_RESET_CLOSED` | 오늘 보낼 수 있는 메일을 모두 보냈거나 요청이 한꺼번에 몰렸습니다. 이메일과 관계없이 모두에게 같습니다. |
| 503 | `MAIL_NOT_CONFIGURED` | 서버에 메일 설정이 없습니다. 준비 중이라고 안내합니다. |
| 500 | `INTERNAL_SERVER_ERROR` | 서버 오류를 안내합니다. 토큰 갱신을 반복하지 않습니다. |
