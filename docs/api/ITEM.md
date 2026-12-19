# 물품 API

물품 한 건은 실물 한 개입니다. 모든 요청에 `Authorization: Bearer <accessToken>`이 필요합니다([토큰 전달](AUTH.md), [권한 규칙](ACCESS_CONTROL.md)).
요청·응답 필드는 서버를 켠 뒤 `/swagger-ui.html`에서도 볼 수 있습니다.

| 권한 | 요청 | 설명 | 성공 |
|---|---|---|---|
| 회원·관리자 | `GET /api/v1/items` | 목록. 대여 가능·대여 중·수리 중만 | 200 |
| 회원·관리자 | `GET /api/v1/items/{id}` | 상세. 분실·폐기는 404 | 200 |
| 관리자 | `GET /api/v1/admin/items` | 전체 상태 목록 | 200 |
| 관리자 | `GET /api/v1/admin/items/{id}` | 전체 상태 상세 | 200 |
| 관리자 | `POST /api/v1/admin/items` | 등록 | 201 |
| 관리자 | `PUT /api/v1/admin/items/{id}` | 이름·분류명·설명 수정 | 200 |
| 관리자 | `PATCH /api/v1/admin/items/{id}/status` | 수리·분실 상태 변경 | 200 |
| 관리자 | `POST /api/v1/admin/items/{id}/dispose` | 폐기 | 200 |

상태 값은 `AVAILABLE`(대여 가능), `RENTED`(대여 중), `REPAIR`(수리 중), `LOST`(분실), `DISPOSED`(폐기)입니다.

## 물품 응답

목록은 이 객체의 배열이고, 나머지는 이 객체 하나를 반환합니다.

```json
{
  "id": 3, "name": "전동드릴", "categoryName": "공구", "description": "18V 충전식",
  "managementCode": "DR-01", "status": "AVAILABLE"
}
```

`categoryName`이 `null`이면 화면에 「미분류」로 표시합니다.

## 목록 검색

`GET /api/v1/items?keyword=드릴&categoryName=공구&status=AVAILABLE`

세 조건은 모두 선택이며 함께 보내면 전부 만족하는 물품만 나옵니다. `keyword`는 이름에 포함된 글자, `categoryName`은 정확히 같은 분류명입니다. 두 값이 공백뿐이면 조건이 없는 것으로 봅니다. `status`에 없는 값을 보내면 400입니다.
회원 목록에서 `LOST`·`DISPOSED`를 고르면 오류가 아니라 빈 배열이 나옵니다.

## 등록

```json
{"name":"전동드릴","categoryName":"공구","description":"18V 충전식","managementCode":"dr-01","status":"AVAILABLE"}
```

| 필드 | 조건 |
|---|---|
| `name` | 필수, 200자 이하 |
| `categoryName` | 선택, 100자 이하. 공백뿐이면 `null`로 저장 |
| `description` | 선택, 2,000자 이하 |
| `managementCode` | 필수, 공백 없는 영문·숫자·특수문자 64자 이하. 대문자로 바꿔 저장하며 중복·변경 불가 |
| `status` | 필수, `AVAILABLE`·`REPAIR`·`LOST` 중 하나 |

## 수정

`name`, `categoryName`, `description`만 바뀝니다. 조건은 등록과 같고, 보내지 않은 분류명과 설명은 `null`이 됩니다. 관리번호와 상태를 함께 보내도 무시합니다.

## 수리·분실 상태 변경

```json
{"status":"REPAIR","reason":"배터리 고장"}
```

`reason`은 필수이고 1,000자 이하입니다. 관리자용 상태 이력에 남으며 응답에는 포함하지 않습니다.

| 현재 상태 | 바꿀 수 있는 상태 |
|---|---|
| `AVAILABLE` | `REPAIR`, `LOST` |
| `REPAIR` | `AVAILABLE` |
| `LOST` | `AVAILABLE` |
| `RENTED`, `DISPOSED` | 없음 |

반납하지 않은 대여가 남은 물품은 `ACTIVE_RENTAL_EXISTS`로 거절합니다. 대여 중 분실된 물품을 `AVAILABLE`로 바꿔 반납 절차를 건너뛰는 것을 막기 위해서입니다.
`RENTED`는 대여·반납으로만, `DISPOSED`는 폐기 API로만 바뀝니다.

## 폐기

```json
{"reason":"수리 불가 파손"}
```

`reason`은 필수이고 1,000자 이하입니다.
`AVAILABLE`·`REPAIR`·`LOST`에서 `DISPOSED`로 바꿉니다. 되돌릴 수 없으며, 반납하지 않은 대여나 대기 중인 대여 요청이 있으면 거절합니다.

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락, 길이 초과, 없는 상태 값 |
| 400 | `INVALID_ITEM_STATUS` | 등록할 수 없는 초기 상태 |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 |
| 403 | `FORBIDDEN` | 회원이 관리자 API 호출 |
| 404 | `ITEM_NOT_FOUND` | 없는 물품, 또는 회원에게 숨긴 물품 |
| 409 | `DUPLICATE_MANAGEMENT_CODE` | 이미 있는 관리번호 |
| 409 | `ITEM_STATUS_NOT_CHANGEABLE` | 허용되지 않은 상태 변경 |
| 409 | `ACTIVE_RENTAL_EXISTS` | 상태를 바꾸려는 물품에 반납하지 않은 대여가 있음 |
| 409 | `ITEM_NOT_DISPOSABLE`, `ITEM_IN_USE` | 폐기할 수 없는 상태이거나 진행 중인 대여·대기 요청이 있음 |
