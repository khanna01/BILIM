<p align="center">
  <a href="https://bilim.tyup.io/"><img src="docs/showcase/bilim.png" width="180" alt="빌림(BILIM)"></a>
</p>

# 빌림 · 공용 물품 대여·반납

**같은 모델의 카메라 두 대를 어떻게 구분할까요?**

빌림은 물품마다 관리번호를 붙여 대여·반납·수리 이력을 구분합니다. 회원이 반납을 신청하면 관리자가 실물과 구성품을 확인해 대여를 마칩니다.

[**3D 팸플릿 열기 (HTML)**](docs/pamphlets/빌림_3D_팜플렛.html) · [제품 소개서 (PDF)](docs/pamphlets/빌림_제품소개서.pdf) · [프로젝트 소개서 (PDF)](docs/pamphlets/빌림_프로젝트소개서.pdf)

제품 소개서에서는 카메라를 찾고 빌리는 과정을, 프로젝트 소개서에서는 AI 추천 검증과 선착순 대여, DB 교착 해결 과정을 살펴볼 수 있습니다.

> **3D로 보는 방법**　HTML 파일 페이지에서 다운로드 버튼으로 파일을 저장한 뒤 브라우저에서 여세요. 표지를 선택해 펼치고 **뒤집기**로 뒷면을 확인할 수 있습니다. 마우스 휠이나 두 손가락으로 확대하고, 휴대폰에서는 **한 면씩** 눌러 읽어 보세요. 두 소개서 모두 오프라인에서 열립니다.

[**빌림 바로가기**](https://bilim.tyup.io/) · [주요 기능](#주요-기능) · [시스템 구성](#시스템-구성) · [시험 결과](docs/test/README.md) · [로컬 실행](#로컬에서-실행하기) · [API와 설계](#문서-찾기)

<p align="center">
  <a href="docs/showcase/list.png"><img src="docs/showcase/list.png" width="75%" alt="PC에서 분류와 대여 상태별로 물품 찾기"></a>
  <a href="docs/showcase/mobile.png"><img src="docs/showcase/mobile.png" width="22.6%" alt="모바일에서 미러리스 카메라의 구성품과 대여 기간 확인하기"></a>
</p>

## 주요 기능

### 회원이 물품을 찾고 대여합니다

이메일이나 Google 계정으로 로그인한 뒤 물품명이나 관리번호로 검색합니다. 무엇을 빌릴지 고민된다면 챗봇에 용도를 설명해 보세요. 추천 카드에서 물품 상세로 이동해 대여 기간과 예상 반납 기한을 확인할 수 있습니다.

일반 물품은 바로 대여합니다. 대여 시작 시각이 정해진 물품은 그 시각부터 신청을 받아 대기열에 접수된 순서대로 처리합니다.

<p align="center">
  <a href="docs/showcase/chat.png"><img src="docs/showcase/chat.png" width="22.6%" alt="모바일 챗봇이 발표 촬영에 맞는 카메라를 추천하는 예시"></a>
  <a href="docs/showcase/detail.png"><img src="docs/showcase/detail.png" width="75%" alt="PC에서 카메라 사진을 넘겨 보고 대여 기간을 선택하는 화면"></a>
</p>

### 회원이 반납을 신청하고 관리자가 확인합니다

회원은 **내 대여**에서 반납을 신청하고, 관리자 확인 전까지 신청을 취소할 수 있습니다. 관리자는 **오늘의 관리 현황**에서 반납 대기 건과 연체 건을 따로 확인합니다.

<p align="center">
  <a href="docs/showcase/rentals.png"><img src="docs/showcase/rentals.png" width="49%" alt="회원의 대여 중인 물품과 반납 대기 중인 물품"></a>
  <a href="docs/showcase/dashboard.png"><img src="docs/showcase/dashboard.png" width="49%" alt="관리자의 반납 대기, 실시간 연체 및 물품 상태 현황"></a>
</p>

### 관리자가 물품과 연체를 관리합니다

관리자는 사진으로 물품 등록 초안을 만들고 번역을 교정합니다. 대여 중인 물품을 분실로 처리하면 대기 중인 반납 신청은 자동 반려되고 대여 기록은 유지됩니다. 연체와 반납 임박 건수는 **정기 집계**에서 집계 시각을 기준으로 확인합니다.

<p align="center">
  <a href="docs/showcase/admin.png"><img src="docs/showcase/admin.png" width="49%" alt="관리번호별 물품 상태 및 상세 수정 화면"></a>
  <a href="docs/showcase/attention.png"><img src="docs/showcase/attention.png" width="49%" alt="집계 시각 기준으로 연체와 반납 임박을 구분하는 화면"></a>
</p>

한국어·영어·일본어·중국어 간체를 지원합니다. 화면 예시에는 실습용 계정과 팀이 Gemini로 생성한 물품 사진을 사용했습니다.

## 시스템 구성

nginx가 Vue 화면을 제공하고 `/api/` 요청을 Spring Boot로 전달합니다. 대여 이력은 MySQL에, 물품과 프로필 사진은 별도 볼륨에 저장합니다.

[![브라우저에서 nginx와 Spring Boot를 거쳐 MySQL 및 사진 저장소에 연결되는 구조](docs/showcase/architecture.png)](docs/showcase/architecture.png)

## 기술 스택

| 구분 | 기술 |
|---|---|
| 백엔드 | Java 21, Spring Boot 4.1.3, Spring Security, Spring Batch 6.0.6, MyBatis, Maven Wrapper |
| 프런트엔드 | JavaScript, Vue 3, Vue Router, Pinia, Axios, Vue I18n, Vite |
| 데이터베이스 | MySQL 8.4, InnoDB, UTC 저장 |
| 외부 연동 | Google 로그인, Resend 메일, 챗봇·번역·사진 등록용 AI API |
| 배포 | Docker Compose, nginx, 외부 공개 시 Cloudflare Tunnel |

## 팀원과 역할

| 팀원 | 주요 담당 |
|---|---|
| 김태엽 | 일정 관리, 공통 UI와 관리자 화면, 물품·회원 관리, 선착순 대여 대기열, 챗봇·다국어, 배포와 부하 시험 환경 |
| 김한나 | 서비스 기획과 초기 화면 설계, 인증·권한, 대여·반납 처리, 내 대여와 연체 조회, Spring Batch 정기 집계와 관리 화면 |

## 로컬에서 실행하기

Docker와 Compose v2, OpenSSL이 필요합니다. 처음에는 이미지와 의존성을 내려받을 수 있어야 합니다. **새 로컬 작업 폴더와 빈 DB 볼륨**에서 시작하세요. 아래 명령은 저장소 루트에서 실행합니다. 기존 프로젝트와 구분하려고 Compose 프로젝트 이름은 `bilim-demo`로 통일했습니다.

### 1. 환경 준비

`.env`가 없을 때 [예시](.env.example)를 복사합니다. `DB_PASSWORD`와 `DB_ROOT_PASSWORD`는 각각 다른 값으로, `JWT_SECRET`은 새 난수로 채우세요. 아래 명령으로 생성한 값을 순서대로 로컬 `.env`에 입력합니다. 실제 값은 저장소에 올리지 않습니다.

```sh
cp -n .env.example .env
chmod 600 .env
openssl rand -hex 24
openssl rand -hex 24
openssl rand -base64 64 | tr -d '\n'
printf '\n'
```

기본 대여 흐름은 외부 API 키 없이 확인할 수 있습니다. 선택 기능을 쓰기 전에 [외부 연동과 배치 설정](docs/deploy/README.md#선택-기능과-외부-연동)을 확인하세요.

### 2. 빈 DB와 앱 시작

```sh
docker compose -p bilim-demo up -d --build --wait
docker compose -p bilim-demo ps
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:5185/api/v1/items
```

`db`, `backend`, `web`이 모두 healthy이고, 로그인하지 않은 물품 요청은 401이어야 합니다. `WEB_PORT`를 변경했다면 URL의 포트도 맞춥니다. 빈 볼륨에서는 [업무 테이블 15개](docs/database/schema.sql)와 [Spring Batch 메타데이터 9개](docs/database/spring-batch-mysql.sql)가 순서대로 생성됩니다. 기존 DB에 초기화 SQL을 다시 실행하지 마세요. [번역 도입 전 DB 갱신](docs/database/README.md#빈-db와-기존-db)은 별도 절차입니다.

### 3. 시연 물품 넣기 (선택)

이 저장소만 내려받았다면 **4단계**로 이동해 관리자가 직접 물품을 등록합니다. 별도 제출 자료의 `02_데이터/` 폴더를 저장소 루트에 둔 경우에는 **회원가입 전에** 아래 명령을 실행합니다.

```sh
docker compose -p bilim-demo exec -T db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" "$MYSQL_DATABASE"' < 02_데이터/sample.sql
```

`IMPORTED`가 나오면 물품 28개에 번역이 각 3건, 사진이 각 2장 또는 5장씩 있는지 `목록.csv`와 대조합니다. `사진.csv`에서 같은 관리번호의 `position`이 1인 사진이 대표이고 `storage_key`는 파일명입니다. 회원 또는 물품이 이미 있으면 `SKIPPED`가 표시됩니다. 이때는 파일을 복사하지 마세요. **최초 적재에 성공한 경우에만** 다음 명령으로 JPEG 74장을 복사합니다.

```sh
docker compose -p bilim-demo cp 02_데이터/images/. backend:/app/uploads/
```

### 4. 관리자와 회원으로 확인하기

1. <http://localhost:5185>에서 관리자용으로 쓸 계정을 먼저 가입합니다. 가입한 이메일을 확인하고 [관리자 생성 절차](docs/deploy/README.md#관리자-계정-만들기)로 이 계정 하나만 관리자로 바꿉니다. 로그인 중이었다면 다시 로그인합니다.
2. 3단계를 생략했다면 관리자가 물품을 대여 가능 상태로 등록합니다. 시연 물품을 적재했다면 `DEMO-CAM-001` 미러리스 카메라의 사진 5장을 확인합니다. 일반 대여 시험용 물품에는 오픈 시각을 지정하지 않습니다.
3. 별도 브라우저에서 일반 회원으로 가입합니다. 물품 상세에서 대여 → 내 대여에서 반납 신청 → 신청 취소 → 재신청 순서로 확인합니다.
4. 관리자가 반납 신청에서 실물과 구성품을 확인하고 반납을 완료합니다. 회원의 완료 이력에 신청 시각과 관리자 처리 시각이 구분되는지 확인합니다.

사용을 마치면 `docker compose -p bilim-demo stop`으로 중지합니다. 볼륨의 DB와 사진은 남습니다.

## 개발과 자동 테스트

- 백엔드는 Java 21에서 `backend/.env.example`을 참고해 `backend/.env`에 격리된 MySQL 접속값과 JWT 설정을 넣습니다. 새 DB에 두 SQL을 순서대로 적용하고 `backend`에서 `sh ./mvnw spring-boot:run`을 실행합니다. API 기본 포트는 8080입니다.
- 프런트는 Node.js `^22.18.0` 또는 `>=24.12.0`에서 `frontend`로 이동해 `npm ci` → `npm run dev` 순으로 실행합니다. [API 프록시·화면 설정](docs/frontend/README.md)을 참고하세요.
- 시험용 MySQL은 개발·운영 DB와 분리합니다. [CI의 전용 DB 세 곳과 환경 변수](.github/workflows/ci.yml)를 준비한 뒤 `backend`에서 `sh ./mvnw -B test`를 실행합니다. 건너뛴 테스트 수까지 확인합니다.
- `frontend`에서는 `npm run check:i18n`과 `npm run build`를 실행합니다. [시험 결과](docs/test/README.md)에 백엔드 CI, 사용자 인수 시험, 부하 시험의 기준 시점과 환경을 구분했습니다.

## 문서 찾기

| 주제 | 문서 |
|---|---|
| 요구사항과 설계 | [기획·구현 대응](docs/database/REQUIREMENTS.md) · [도메인](docs/domain/DOMAIN_SPEC.md) · [ERD](docs/database/ERD.md) · [테이블](docs/database/TABLES.md) · [트랜잭션](docs/database/TRANSACTIONS.md) |
| 회원과 권한 | [가입·내 정보](docs/api/MEMBER.md) · [인증](docs/api/AUTH.md) · [접근 제어](docs/api/ACCESS_CONTROL.md) |
| 물품과 대여 | [물품·번역](docs/api/ITEM.md) · [대여·반납](docs/api/RENTAL.md) · [시각 오픈](docs/api/RENTAL_QUEUE.md) · [연체 판정](docs/api/MY_RENTALS_GUIDE.md) |
| 관리자 | [현황·집계](docs/api/ADMIN.md) · [회원 관리](docs/api/ADMIN_MEMBER.md) · [배치](docs/test/RENTAL_ATTENTION.md) |
| AI | [챗봇 API](docs/api/CHAT.md) · [질문·추천](docs/ai/CHATBOT.md) · [사진 초안](docs/ai/ITEM_DRAFT.md) |
| 구현과 운영 | [프런트](docs/frontend/README.md) · [시스템 구성·배포](docs/deploy/README.md) · [시험](docs/test/README.md) · [협업 규칙](docs/collaboration/README.md) |

구현 기준은 2026년 12월 23일 [`b4aef4e`](https://github.com/khanna01/BILIM/tree/b4aef4e2a368570413237cef590eab6094c1d16e)입니다.
