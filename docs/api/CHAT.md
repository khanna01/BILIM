# 챗봇 API

빌림 사용법을 묻거나 상황에 맞는 물품을 추천받습니다. 회원(`MEMBER`)만 쓸 수 있습니다. 프롬프트와 구현 설명은 [챗봇](../ai/CHATBOT.md)에 있습니다.

## 질문하기

```http
POST /api/v1/chat
Authorization: Bearer <accessToken>
Content-Type: application/json

{ "message": "발표를 촬영하려는데 뭘 빌리면 좋을까요?" }
```

`message`는 필수이고 300자까지입니다. 공백만 보낼 수 없습니다.

```json
{
  "answer": "삼각대를 권합니다. 휴대폰 거치대가 있어 혼자서도 발표를 찍을 수 있습니다.",
  "items": [{ "id": 7, "name": "삼각대", "categoryName": "촬영 장비" }],
  "itemsExcluded": false,
  "remainingToday": 19
}
```

| 필드 | 내용 |
|---|---|
| `answer` | AI가 쓴 글. **HTML로 그리지 말고 글자로만 출력합니다** |
| `items` | 추천 물품. 서버가 지금 빌릴 수 있는지 확인한 것만 들어 있고, 없으면 빈 배열입니다. `id`로 상세 화면에 연결합니다. `categoryName`은 `null`일 수 있습니다 |
| `itemsExcluded` | 추천한 물품 중 답하는 사이 빌릴 수 없게 되어 뺀 것이 있으면 `true`. `answer`에는 그 물품이 남아 있을 수 있으므로 화면에서 알립니다 |
| `remainingToday` | 오늘 더 물을 수 있는 횟수 |

- 질문마다 따로 답합니다. 이전 질문을 기억하지 않습니다.
- 응답까지 최대 35초 정도 걸릴 수 있으니 화면에 진행 중 표시가 필요합니다.
- 대여와 반납을 대신하지 않습니다. 이 API는 아무 데이터도 바꾸지 않습니다.

## 오류

| HTTP | 코드 | 원인 | 다시 시도 |
|---|---|---|---|
| 400 | `INVALID_INPUT` | 질문이 비었거나 300자를 넘음 | 고쳐서 |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 | |
| 403 | `FORBIDDEN` | 관리자 토큰 | |
| 429 | `CHAT_LIMIT_EXCEEDED` | 이 회원이 오늘 20회를 다 씀 | 내일 |
| 429 | `CHAT_CLOSED` | 전체 회원이 오늘 200회를 다 씀 | 내일 |
| 429 | `CHAT_BUSY` | 앞 질문에 답하는 중이거나, 동시에 묻는 회원이 많음 | 잠시 후 |
| 502 | `AI_REQUEST_FAILED` | AI 호출 실패·시간 초과, 알아볼 수 없는 답, 없는 물품을 추천한 답 | 바로 가능 |
| 503 | `AI_NOT_CONFIGURED` | 서버에 AI 키가 없음 | |
