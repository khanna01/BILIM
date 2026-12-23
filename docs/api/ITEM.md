# 물품 API

물품 한 건은 실물 한 개입니다. 사진 파일 조회를 뺀 모든 요청에 `Authorization: Bearer <accessToken>`이 필요합니다([토큰 전달](AUTH.md), [권한 규칙](ACCESS_CONTROL.md)).
요청·응답 필드는 백엔드를 직접 실행한 뒤 `/swagger-ui.html`에서도 볼 수 있습니다.

| 권한 | 요청 | 설명 | 성공 |
|---|---|---|---|
| 회원·관리자 | `GET /api/v1/items` | 목록. 대여 가능·대여 중·수리 중만 | 200 |
| 회원·관리자 | `GET /api/v1/items/{id}` | 상세. 분실·폐기는 404 | 200 |
| 관리자 | `GET /api/v1/admin/items` | 전체 상태 목록. 관리번호로도 검색 | 200 |
| 관리자 | `GET /api/v1/admin/items/{id}` | 전체 상태 상세 | 200 |
| 관리자 | `POST /api/v1/admin/items` | 등록 | 201 |
| 관리자 | `PUT /api/v1/admin/items/{id}` | 이름·분류명·설명 수정 | 200 |
| 관리자 | `GET /api/v1/admin/items/{id}/status-history` | 물품 상태 변경 이력 | 200 |
| 관리자 | `PATCH /api/v1/admin/items/{id}/status` | 수리·분실 상태 변경 | 200 |
| 관리자 | `POST /api/v1/admin/items/{id}/dispose` | 폐기 | 200 |
| 관리자 | `PUT`·`DELETE /api/v1/admin/items/{id}/available-from` | 오픈 시각 지정·해제([시각 오픈 대기열](RENTAL_QUEUE.md#오픈-시각-관리자)) | 200 |
| 관리자 | `POST /api/v1/admin/items/{id}/images` | 사진 추가 | 201 |
| 관리자 | `PUT /api/v1/admin/items/{id}/images/{imageId}` | 사진 교체 | 200 |
| 관리자 | `DELETE /api/v1/admin/items/{id}/images/{imageId}` | 사진 삭제 | 204 |
| 관리자 | `POST /api/v1/admin/items/draft` | 사진으로 등록 초안 만들기 | 200 |
| 관리자 | `GET /api/v1/admin/items/{id}/translations` | 재검토 대상 언어 | 200 |
| 관리자 | `GET /api/v1/admin/items/{id}/translations/{locale}` | 언어별 번역·버전 조회 | 200 |
| 관리자 | `POST /api/v1/admin/items/{id}/translations/{locale}/regenerate` | 번역 초안 생성, 저장 전 | 200 |
| 관리자 | `PUT /api/v1/admin/items/{id}/translations/{locale}` | 교정본·자동 갱신 여부 저장 | 200 |
| 로그인 없이 | `GET /api/v1/item-images/{파일 이름}` | 사진 파일 | 200 |

상태 값은 `AVAILABLE`(대여 가능), `RENTED`(대여 중), `REPAIR`(수리 중), `LOST`(분실), `DISPOSED`(폐기)입니다.

## 물품 응답

물품 목록은 이 객체를 `items`에 담은 페이지 응답입니다([목록 검색](#목록-검색)). 물품 상세·등록·정보 수정은 이 객체 하나를 반환합니다.

```json
{
  "id": 3, "name": "전동드릴", "categoryName": "공구", "description": "18V 충전식",
  "managementCode": "DR-01", "status": "AVAILABLE", "availableFrom": null,
  "sourceLocale": "ko", "sourceVersion": 1, "original": null, "manual": false,
  "images": [{"id": 8, "position": 1, "url": "/api/v1/item-images/5f0c6f0e-6a53-4c0e-9d0b-0f2f7f1f3a11.jpg"}]
}
```

`categoryName`이 `null`이면 화면에 「미분류」로 표시합니다.
`availableFrom`은 시각 오픈 물품의 오픈 시각(오프셋 없는 UTC)입니다. `null`이면 바로 빌릴 수 있고, 값이 있으면 [대기열](RENTAL_QUEUE.md)로만 빌립니다.
`images`는 `position` 오름차순이고 첫 번째가 대표 사진입니다. 사진이 없으면 빈 배열이며 화면에서 기본 이미지를 보여 줍니다.

`sourceLocale`은 등록한 언어이고 `sourceVersion`은 물품명·설명이 바뀔 때 증가합니다. 회원용 목록·상세에서 `?locale=en`처럼 요청하면 최신 번역이 있을 때 `name`과 `description`에 번역을, `original`에 원문 두 필드를 담습니다. `manual`은 자동 갱신을 꺼 둔 관리자 교정본인지를 나타냅니다. 원문을 보여 줄 때 `original`은 `null`입니다. [번역과 교정](#물품명과-설명-번역-109)

`ItemResponse`에는 작성자가 없습니다. 관리자만 [상태 이력](#물품-상태-이력)에서 등록을 처리한 사람을 확인할 수 있습니다.

## 목록 검색

```http
GET /api/v1/items?keyword=드릴&categoryName=공구&status=AVAILABLE&page=1&size=20
```

| 요청 값 (모두 선택) | 설명 |
|---|---|
| `keyword` | 원문명·해당 언어 번역명·관리번호 검색 |
| `locale` | 회원용 목록·상세에서 선택. `ko`, `en`, `ja`, `zh-CN` |
| `categoryName` | 정확히 같은 분류명 |
| `status` | 물품 상태. 없는 값을 보내면 400 |
| `page`, `size` | [목록 공통 형식](ADMIN.md#목록-공통-형식-c17-제안). 기본값 1, 20 |

```json
{ "items": [], "page": 1, "size": 20, "total": 57 }
```

- 함께 보낸 조건을 전부 만족하는 물품만 나옵니다. `keyword`와 `categoryName`이 공백뿐이면 조건이 없는 것으로 봅니다.
- 회원 목록은 대여 가능 → 대여 중 → 수리 중 순서로 정렬한 뒤 페이지를 나눕니다. 오픈 예정 물품은 저장된 상태인 대여 가능 그룹에 포함합니다.
- 각 상태 안에서는 최신 등록순입니다. `sort=name`을 보내면 각 그룹에서 이름 오름차순, 같은 이름은 최신순으로 표시합니다. 관리자 목록은 상태 구분 없이 최신 등록순입니다.
- `total`은 조건에 맞는 전체 건수입니다. 회원 목록의 `total`에는 분실·폐기 물품이 들어가지 않습니다.
- 회원 목록에서 `LOST`·`DISPOSED`를 고르면 오류가 아니라 `items`가 빈 배열이고 `total`이 0입니다.

## 등록

```json
{"name":"전동드릴","sourceLocale":"ko","categoryName":"공구","description":"18V 충전식","managementCode":"dr-01","status":"AVAILABLE"}
```

| 필드 | 조건 |
|---|---|
| `name` | 필수, 200자 이하 |
| `sourceLocale` | 생략 시 `ko`. `ko`·`en`·`ja`·`zh-CN` 중 하나이며 등록 후 고정 |
| `categoryName` | 선택, 100자 이하. 공백뿐이면 `null`로 저장. 화면과 AI 초안은 9개 분류를 사용하며 API에서 목록 소속 여부를 검사하지 않음 |
| `description` | 선택, 2,000자 이하 |
| `managementCode` | 필수, 공백 없는 영문·숫자·특수문자 64자 이하. 대문자로 바꿔 저장하며 중복·변경 불가 |
| `status` | 필수, `AVAILABLE`·`REPAIR`·`LOST` 중 하나 |

## 수정

최초 등록자와 관계없이 관리자가 공동으로 수정합니다. `name`, `categoryName`, `description`만 바뀝니다. 조건은 등록과 같고, 보내지 않은 분류명과 설명은 `null`이 됩니다. 관리번호와 상태를 함께 보내도 무시합니다.

## 물품 상태 이력

`GET /api/v1/admin/items/{id}/status-history?page=1&size=10`

관리자만 조회합니다. 등록, 수리 시작·완료, 대여·반납, 분실·폐기 등 저장된 상태 변경을 최신순으로 반환합니다. 시각이 같으면 이력 번호가 큰 순서입니다.

- 응답은 `items`, `page`, `size`, `total`입니다. 기본 1쪽, 10건이며 최대 100건입니다.
- 각 행은 이력 번호 `id`, 변경 전후 `fromStatus`(등록 시 null)와 `toStatus`, 처리 사유 `reason`, 처리자의 현재 이름 `actorName`, 변경 시각 `createdAt`(UTC)을 포함합니다.
- 이력이 없으면 빈 배열이며 없는 물품은 404, 일반 회원은 403입니다.

## 수리·분실 상태 변경

```json
{"status":"REPAIR","reason":"배터리 고장"}
```

`reason`은 필수이고 1,000자 이하입니다. 관리자용 상태 이력에 남으며 응답에는 포함하지 않습니다.

| 현재 상태 | 바꿀 수 있는 상태 |
|---|---|
| `AVAILABLE` | `REPAIR`, `LOST` |
| `REPAIR` | `AVAILABLE` |
| `LOST` (대여 없음) | `AVAILABLE` |
| `LOST` (대여 중 분실) | `RENTED` |
| `RENTED` | `LOST` |
| `DISPOSED` | 없음 |

대여 중 전환(`RENTED ↔ LOST`)을 뺀 나머지는 반납하지 않은 대여가 없을 때만 할 수 있습니다. 대여가 남아 있으면 `ACTIVE_RENTAL_EXISTS`로 거절합니다. 대여 중 분실된 물품을 `AVAILABLE`로 바꿔 반납 절차를 건너뛰는 것을 막기 위해서입니다.
`AVAILABLE`에서 `RENTED`로는 대여로만, `DISPOSED`로는 폐기 API로만 바뀝니다.

### 대여 중 분실과 되찾음

`RENTED ↔ LOST`는 관리자가 화면에서 본 대여 번호 `rentalId`를 함께 보냅니다. 관리자 대여 목록을 `itemId`와 `progress=UNRETURNED`로 조회하면 얻을 수 있습니다([관리자 API](ADMIN.md)).

```json
{"status":"LOST","reason":"회원이 잃어버렸다고 알림","rentalId":93}
```

| 전환 | 함께 바뀌는 것 |
|---|---|
| `RENTED → LOST` | 대여는 끝나지 않고 미반납으로 남습니다. 대기 중인 반납 신청은 `REJECTED`가 되고, 반납으로 인정되지 않으므로 기한이 지났으면 다시 연체입니다 |
| `LOST → RENTED` | 반납 기한은 그대로입니다. 반려된 신청은 되살아나지 않으며 회원이 새로 신청해야 합니다 |

- 분실 상태에서는 반납을 새로 신청할 수 없습니다(`RETURN_CONFLICT`). 관리자가 물건을 직접 돌려받았을 때도 `RENTED`로 되돌린 뒤 회원의 신청을 받아 확인합니다.
- 반려된 신청의 공개 사유(`publicReason`)에는 서버가 정한 안내 문구가 들어갑니다. 요청의 `reason`은 관리자용 이력에만 남고 회원에게 보이지 않습니다.
- `rentalId`가 지금 남아 있는 대여와 다르면 `ITEM_STATUS_NOT_CHANGEABLE`로 거절합니다. 화면을 열어 둔 사이 A가 반납하고 B가 빌렸을 때, B의 대여가 분실로 바뀌는 것을 막습니다. 대여가 있는데 `rentalId`를 보내지 않으면 `ACTIVE_RENTAL_EXISTS`입니다. 두 경우 모두 물품을 다시 조회합니다.

## 폐기

```json
{"reason":"수리 불가 파손"}
```

`reason`은 필수이고 1,000자 이하입니다.
관리자가 사유를 입력하고 확인하면 `AVAILABLE`·`REPAIR`·`LOST`에서 `DISPOSED`로 바꿉니다. 대여 이력이 없는 물품도 행은 보존합니다. 회원 목록과 상세에서는 제외하고, 관리자는 물품과 처리 이력을 계속 조회합니다. 사진 삭제는 별도 요청입니다. 되돌릴 수 없으며, 반납하지 않은 대여나 대기 중인 대여 요청이 있으면 거절합니다.

## 사진

물품을 먼저 등록한 뒤 받은 `id`로 사진을 추가합니다. 요청은 JSON이 아니라 `multipart/form-data`입니다.

| 동작 | 파트 이름 | 응답 |
|---|---|---|
| 추가 | `files` (1~5장) | 그 물품의 전체 사진 배열 |
| 교체 | `file` (1장) | 교체된 사진 |
| 삭제 | 없음 | 본문 없음 |

```js
const form = new FormData()
for (const file of selectedFiles) form.append('files', file)
await api.post(`/api/v1/admin/items/${id}/images`, form)
```

- JPG·PNG만, 한 장에 20MB(20,971,520바이트)까지, 물품마다 5장까지 올릴 수 있습니다. 확장자가 아니라 파일 내용으로 확인합니다.
- 한 요청에 보내는 사진은 모두 합쳐 90MB까지입니다. 사이트 앞의 Cloudflare 무료 요금제가 한 요청에 100MB까지만 받기 때문입니다. 넘으면 나눠서 추가합니다.
- 화소는 5,000만 화소 휴대폰 사진(가로×세로 50,331,648)까지, 한 변은 20,000화소까지 받습니다. 그림을 여러 번에 나눠 담은 JPG(progressive 등)는 펼칠 때 메모리를 많이 써서 1,250만 화소까지만 받습니다.
- 여러 장 중 하나라도 거절되면 한 장도 저장하지 않습니다.
- 새 사진은 빈 자리 중 가장 앞 번호에 들어갑니다. 1번을 지우고 새로 올리면 새 사진이 대표가 됩니다. 순서를 유지하며 바꾸려면 교체를 씁니다.
- 교체하면 `position`과 `id`는 그대로이고 `url`이 바뀝니다.

`url`은 서버 주소를 뺀 경로입니다. 화면에서는 API 서버 주소를 앞에 붙여 `<img src>`에 넣습니다. 토큰을 자동으로 붙이는 axios로 받으면 토큰이 만료됐을 때 401이 날 수 있습니다. `<img>`는 토큰을 보낼 수 없으므로 이 경로만 로그인 없이 열립니다. 파일 이름이 추측할 수 없는 UUID라 목록에서 주소를 받은 사람만 열 수 있지만, 주소를 알면 분실·폐기 물품의 사진도 열립니다.
### 저장되는 파일

원본이 아니라 서버가 새로 만든 파일을 저장합니다.

- 촬영 위치·시각·기종 같은 정보(EXIF)는 남지 않습니다.
- 세로로 찍은 휴대폰 사진은 똑바로 세워 저장합니다.
- 긴 변이 2,000화소를 넘으면 2,000화소로 줄입니다. 형식(JPG·PNG)과 PNG의 투명한 부분은 유지합니다.
- 새로 만든 파일은 5MB(5,242,880바이트)까지 저장합니다. 올릴 때의 20MB와 다른 제한입니다. JPG는 줄이면 1MB 안팎이라 걸리지 않지만, PNG로 저장한 사진은 줄여도 5MB를 넘어 `ITEM_IMAGE_NOT_STORABLE`로 거절될 수 있으니 JPG로 올립니다.
- JPG는 다시 압축하므로 화질이 조금 낮아집니다.
- 메모리를 지키려고 서버 전체에서 한 장씩 처리합니다. 요청마다 차례를 한 번 기다리고, 30초 안에 오지 않으면 `ITEM_IMAGE_BUSY`로 거절합니다.

### 서버 설정

사진은 `UPLOAD_DIR` 폴더(기본값은 실행 위치의 `uploads`)에 저장합니다. 배포할 때는 서버를 새로 올려도 지워지지 않는 절대 경로로 지정하고, DB와 함께 백업합니다.
앞단에 nginx를 두면 `client_max_body_size`를 91MB보다 크게 올려야 합니다(기본값 1MB).

## AI 등록 초안

사진 한 장으로 이름·분류·설명 초안을 만듭니다. 아무것도 저장하지 않으므로, 관리자가 확인한 뒤 등록과 사진 추가를 차례로 호출합니다. 프롬프트와 구현 설명은 [AI 물품 등록 초안](../ai/ITEM_DRAFT.md)에 있습니다.

`POST /api/v1/admin/items/draft`에 `multipart/form-data`로 `file` 한 장을 보냅니다. 사진 조건은 사진 추가와 같습니다.

```json
{"name": "소니 A7M4", "categoryName": "촬영 장비", "description": "모델: Sony A7 IV\n사양: 3300만 화소 / E마운트 [확인]\n구성품: 본체 1, 렌즈 1\n특이사항: 사진에서 보이는 하자 없음"}
```

- 알아내지 못한 값은 `null`입니다. 이름과 설명을 둘 다 알아내지 못하면 초안 대신 502로 응답합니다. `categoryName`은 `촬영 장비`, `컴퓨터`, `음향·발표`, `충전·케이블`, `공구`, `문구`, `생활`, `여가`, `기타` 중 하나이거나 `null`입니다.
- `description`은 항상 모델, 사양, 크기·무게, 구성품, 특이사항 순서로 한 줄씩이고, 알아내지 못한 항목은 줄이 빠집니다. 줄 끝의 `[확인]`은 AI가 기억으로 채운 값이라는 표시입니다. 관리자가 확인하고 지운 뒤 저장합니다.
- 관리번호와 상태는 주지 않습니다. 관리자가 직접 입력합니다.
- 응답까지 최대 35초 정도 걸릴 수 있으니 화면에 진행 중 표시가 필요합니다.
- `AI_REQUEST_FAILED`나 `AI_NOT_CONFIGURED`가 오면 안내를 띄우고 직접 입력하게 합니다.

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락, 길이 초과, 없는 상태 값, 페이지 범위 오류, 사진 파트 누락 |
| 400 | `INVALID_ITEM_STATUS` | 등록할 수 없는 초기 상태 |
| 400 | `INVALID_ITEM_IMAGE` | JPG·PNG로 열 수 없는 파일, 화소 상한 초과, 인쇄용(CMYK) JPG |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 |
| 403 | `FORBIDDEN` | 회원이 관리자 API 호출 |
| 404 | `ITEM_NOT_FOUND` | 없는 물품, 또는 회원에게 숨긴 물품 |
| 404 | `ITEM_IMAGE_NOT_FOUND` | 없는 사진, 또는 다른 물품의 사진 |
| 409 | `DUPLICATE_MANAGEMENT_CODE` | 이미 있는 관리번호 |
| 409 | `ITEM_STATUS_NOT_CHANGEABLE` | 허용되지 않은 상태 변경, 또는 그 사이 대여가 끝나거나 바뀜 |
| 409 | `ACTIVE_RENTAL_EXISTS` | 상태를 바꾸려는 물품에 반납하지 않은 대여가 있음(대여 중 분실·되찾음은 `rentalId`를 보내지 않았을 때) |
| 409 | `ITEM_NOT_DISPOSABLE`, `ITEM_IN_USE` | 폐기할 수 없는 상태이거나 진행 중인 대여·대기 요청이 있음 |
| 409 | `ITEM_IMAGE_LIMIT_EXCEEDED` | 사진이 5장을 넘게 됨 |
| 413 | `ITEM_IMAGE_TOO_LARGE` | 올린 사진 한 장이 20MB를 넘거나 요청 전체가 91MB(사진 90MB + 부가 정보)를 넘음 |
| 413 | `ITEM_IMAGE_NOT_STORABLE` | 새로 만든 저장 파일이 5MB를 넘음(주로 PNG), 또는 1,250만 화소를 넘는 progressive 등의 JPG |
| 503 | `ITEM_IMAGE_BUSY` | 사진을 올리는 사람이 많아 30초 안에 차례가 오지 않음 |
| 502 | `AI_REQUEST_FAILED` | AI 호출 실패·시간 초과, 또는 알아볼 수 없는 답 |
| 503 | `AI_NOT_CONFIGURED` | 서버에 AI 키가 없음 |

## 물품명과 설명 번역 (#109)

등록할 때 `sourceLocale`에 `ko`(기본), `en`, `ja`, `zh-CN` 중 하나를 보낸다. 등록 후에는 고정된다.
회원 목록·상세에 `?locale=en`을 붙이면 그 언어의 최신 READY 번역을 name과 description으로 반환한다.
번역을 표시한 경우 original에 원문 두 필드를 담으며 manual은 관리자가 자동 갱신을 끈 교정본인지 나타낸다.
언어 미지정, 누락, 실패, 생성 중, 재검토 중이면 원문을 표시한다. 원문명·선택 언어 번역명·관리번호를 검색하고 이름순은 표시명 기준이다.
내 대여 목록도 같은 locale을 받아 translatedName을 추가한다. itemName은 대여 당시 원문이다.
비공개 물품의 현재 번역은 노출하지 않는다. 관리자 목록과 챗봇은 원문을 사용한다.

관리자 전용 경로는 `/api/v1/admin/items/{id}/translations`이며 GET은 검토가 필요한 언어 목록을 반환한다.

| 하위 경로 | 동작 |
|---|---|
| GET /{locale} | sourceVersion, revision, state, manual, text(name, description) 조회. 번역이 없으면 EMPTY, revision 0 |
| POST /{locale}/regenerate | 현재 원문으로 AI 초안과 sourceVersion만 반환. 저장하지 않음 |
| PUT /{locale} | sourceVersion, revision, name(최대 200), description(최대 2000), autoUpdate(선택, 기본 false)를 보내 저장. 원문 설명이 있으면 번역 설명도 필수 |

원문 언어로 번역 저장은 400, 이전 버전으로 저장은 409 TRANSLATION_CONFLICT다.
등록과 원문 이름·설명 변경은 같은 트랜잭션에서 자동 갱신 대상 언어를 PENDING으로 예약한다.
관리자가 AI 초안의 이름과 설명을 그대로 저장하면 autoUpdate=true로 보내 해당 언어의 다음 원문 변경부터 자동 번역을 재개한다.
재번역 버튼만 누르거나 생성을 취소·실패하면 기존 설정은 유지된다.
직접 입력하거나 초안을 수정해 저장한 언어는 원문 변경 시 REVIEW로 보존한다. 새 원문과 비교해 저장해야 다시 표시된다.
단일 서버의 전용 작업 스레드가 한 번에 한 언어씩 처리한다. 실패한 언어는 FAILED로 남겨 자동 재시도 비용을 막는다.
여러 서버에서는 한 대만 작업을 켜고 나머지 서버의 백엔드 프로세스에 `BILIM_TRANSLATIONS_ENABLED=false`를 전달한다. 기본 Compose의 전달 범위는 [배포 문서](../deploy/README.md)를 참고한다.
챗봇과 같은 AI 설정을 사용한다. 기본 모델(GMS_MODEL) 호출 오류·시간 초과·빈 응답 시 예비 키가 있으면 GEMINI_MODEL로 한 번 더 요청한다.
두 모델에 전달되는 물품 데이터는 원문 이름과 설명이다. 응답이 비어 있지 않지만 JSON이 잘못된 경우에는 저장하지 않고 실패로 처리한다.
자동 번역은 물품당 최대 3개 언어, 수동 생성은 클릭당 한 언어를 요청한다. 폴백이 발생하면 언어당 최대 두 번의 외부 호출이 발생한다.

### 기존 DB 적용

1. 대상 DB와 백업을 확인한다. [기존 DB 변경 SQL](../database/109-translations.sql)을 새 서버 버전 시작 전에 한 번 적용한다. 신규 설치는 schema.sql에 이미 번역이 포함되어 있다. 이어서 spring-batch-mysql.sql을 적용한다.
2. 기존 원문 언어의 기본값은 ko다. 다른 언어로 등록한 물품은 번역 전에 source_locale을 확인해 맞춘다.
3. AI 설정과 비용을 확인하고 [일괄 예약 SQL](../database/109-backfill.sql)의 ID 범위를 정한다. 공개 상태의 물품 중 번역 행이 없는 언어만 예약한다. 기본값은 0건이다.
4. `SELECT state, COUNT(*) FROM item_translations GROUP BY state`로 확인한다. 배포를 되돌릴 때는 작업을 중지하고 이전 앱으로 복구한다. 기존 원문과 대여 기록은 그대로이며 교정본이 든 번역 테이블은 보존한다.
