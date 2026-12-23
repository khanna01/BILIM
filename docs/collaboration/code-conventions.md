# 코드 컨벤션

2026-12-23의 구현 버전과 MyBatis 사용 여부는 [README](../../README.md), 자동 검사 범위는 [협업 규칙의 적용 현황](README.md)을 참고합니다. 아래 결정 열은 회의 당시 기록을 유지합니다.

문서 상태: C01, C24~C26은 미정이며 나머지 코드 규칙과 공통 용어는 확정입니다. 각 표의 팀 결정 열을 기준으로 적용합니다.

Spring Boot의 기본 설정과 별개로, 이름·계층별 책임·예외·응답·트랜잭션·테스트 규칙을 팀에서 통일합니다. 아래 MyBatis 관련 제안은 MyBatis 채택 시 적용합니다.

## 개발 환경·포맷

| ID | 정할 항목 | 제안 | 팀 결정 | 상태 |
|---|---|---|---|---|
| C01 | 기술 스택·버전 | Java·Spring Boot·MyBatis/JPA·MySQL·Vue 및 빌드 도구의 정확한 버전을 합의하고 README에 기록. 기존 요구사항과 대조 | 미정 | 미정 |
| C02 | 코드 포매터 | Maven에서 공통 포맷 적용·검사 | Spotless + google-java-format, pom.xml에서 버전 고정. 커밋 전 apply, PR에서 check. 설정 예시는 maven-formatter.md 참조 | 확정 |
| C03 | 공통 파일 형식 | UTF-8, LF, 파일 끝 개행. `.editorconfig`로 지원 가능한 기본 형식 통일 | UTF-8, LF, 파일 끝 개행. `.editorconfig`로 지원 가능한 기본 형식 통일 | 확정 |
| C04 | import·포맷 변경 | 와일드카드 import 금지, 미사용 import 제거. 전체 포맷 변경은 기능 수정과 분리 | 와일드카드 import 금지, 미사용 import 제거. 전체 포맷 변경은 기능 수정과 분리 | 확정 |

## 이름·주석·객체

| ID | 정할 항목 | 제안 | 팀 결정 | 상태 |
|---|---|---|---|---|
| C05 | 클래스·메서드·변수 | 클래스 PascalCase, 메서드·변수 camelCase, 패키지 소문자 | 클래스 PascalCase, 메서드·변수 camelCase, 패키지 소문자 | 확정 |
| C06 | 상수·enum | UPPER_SNAKE_CASE. 상태는 enum으로 정의하고 문자열을 여러 곳에 직접 작성하지 않음 | UPPER_SNAKE_CASE. 상태는 enum으로 정의하고 문자열을 여러 곳에 직접 작성하지 않음 | 확정 |
| C07 | 클래스 역할 이름 | `RentalController`, `RentalService`, `RentalMapper`처럼 역할 접미사 사용 | `RentalController`, `RentalService`, `RentalMapper`처럼 역할 접미사 사용 | 확정 |
| C08 | DTO 이름 | `CreateRentalRequest`, `RentalDetailResponse`처럼 동작·용도와 방향 표시. DB 객체를 그대로 API 응답으로 반환하지 않음 | `CreateRentalRequest`, `RentalDetailResponse`처럼 동작·용도와 방향 표시. DB 객체를 그대로 API 응답으로 반환하지 않음 | 확정 |
| C09 | 주석·이름 | 의미 없는 축약어 지양. 주석은 코드 반복 설명보다 업무상 이유·제약을 설명. TODO에는 관련 이슈 표시 | 의미 없는 축약어 지양. 주석은 코드 반복 설명보다 업무상 이유·제약을 설명. TODO에는 관련 이슈 표시 | 확정 |
| C10 | Lombok·불변성 | 생성자 주입, 필요한 범위에 `@RequiredArgsConstructor`·`@Getter` 사용. `@Data`·전체 setter 자동 생성은 필요성을 검토. DTO는 record 사용 | 생성자 주입, 필요한 범위에 `@RequiredArgsConstructor`·`@Getter` 사용. `@Data`·전체 setter 자동 생성은 필요성을 검토. DTO는 record 사용 | 확정 |

## 구조·계층·트랜잭션

| ID | 정할 항목 | 제안 | 팀 결정 | 상태 |
|---|---|---|---|---|
| C11 | 패키지 구조 | 기능별 패키지 안에 controller/service/mapper/domain/dto 배치. 작은 기능은 불필요하게 세분화하지 않음 | 기능별 패키지 안에 controller/service/mapper/domain/dto 배치. 작은 기능은 불필요하게 세분화하지 않음 | 확정 |
| C12 | Controller 책임 | HTTP 요청·형식 검증, 인증 사용자 연결, 응답 반환. 업무 판단·SQL 작성 금지 | HTTP 요청·형식 검증, 인증 사용자 연결, 응답 반환. 업무 판단·SQL 작성 금지 | 확정 |
| C13 | Service 책임 | 대여 가능 여부·소유권·회원 상태·상태 전이 검증. HTTP 응답 객체에 의존하지 않음 | 대여 가능 여부·소유권·회원 상태·상태 전이 검증. HTTP 응답 객체에 의존하지 않음 | 확정 |
| C14 | Mapper 책임 | SQL 실행·조회·변경. MyBatis 사용 시 업무 흐름은 Service에서 조정. SQL 값 파라미터는 **`#{}` 사용**으로 바인딩(예: `WHERE item_id = #{itemId}`). `${}`로 사용자 입력을 직접 연결하지 않음. 컬럼명·정렬 방향처럼 값 바인딩이 불가능한 항목은 허용 목록으로 검증 | SQL 실행·조회·변경. MyBatis 사용 시 업무 흐름은 Service에서 조정. SQL 값 파라미터는 **`#{}` 사용**으로 바인딩(예: `WHERE item_id = #{itemId}`). `${}`로 사용자 입력을 직접 연결하지 않음. 컬럼명·정렬 방향처럼 값 바인딩이 불가능한 항목은 허용 목록으로 검증 | 확정 |
| C15 | 트랜잭션·동시성 | 업무 단위 Service에 `@Transactional`. 대여 기록+물품 상태, 반납 신청 완료+대여 종료+물품 상태를 원자적으로 처리. 동시 대여는 조건부 UPDATE 또는 잠금 방식 별도 확정 | 업무 단위 Service에 `@Transactional`. 대여 기록+물품 상태, 반납 신청 완료+대여 종료+물품 상태를 원자적으로 처리. 동시 대여는 조건부 UPDATE 또는 잠금 방식 별도 확정 | 확정 |

`@Transactional` 선언만으로 동일 물품의 동시 대여가 자동 방지되지는 않습니다. 선택한 동시성 제어 방식은 실제 MySQL에서 검증합니다.

### 패키지 예시

```text
com.example.rental
├── auth
├── member
├── item
├── rental
│   ├── controller
│   ├── service
│   ├── mapper
│   ├── domain
│   └── dto
├── returnrequest
└── common
    ├── config
    └── exception
```

## API·예외·DB·보안

| ID | 정할 항목 | 제안 | 팀 결정 | 상태 |
|---|---|---|---|---|
| C16 | API 경로·명세 | `/api/v1/items`, `/api/v1/rentals`처럼 자원 중심. 반납 신청·완료·반려의 경로와 HTTP 메서드는 API 명세에 고정 | `/api/v1/items`, `/api/v1/rentals`처럼 자원 중심. 반납 신청·완료·반려의 경로와 HTTP 메서드는 API 명세에 고정 | 확정 |
| C17 | 성공 응답 | DTO 직접 반환을 기본안으로 논의. 공통 래퍼 채택 여부와 페이지 응답의 items/total/page/size 필드 및 페이지 시작 번호를 함께 결정 | DTO 직접 반환을 기본안으로 논의. 공통 래퍼 채택 여부와 페이지 응답의 items/total/page/size 필드 및 페이지 시작 번호를 함께 결정 | 확정 |
| C18 | 오류 응답·상태 코드 | 공통 `code`, `message` 구조. 400 입력 오류, 401 미인증, 403 권한 없음, 404 대상 없음, 409 상태 충돌. 프런트는 message 문자열 대신 code로 분기 | 공통 `code`, `message` 구조. 400 입력 오류, 401 미인증, 403 권한 없음, 404 대상 없음, 409 상태 충돌. 프런트는 message 문자열 대신 code로 분기 | 확정 |
| C19 | 검증·예외 처리 | 형식은 Bean Validation, 업무 규칙은 Service. 예상 가능한 업무 실패는 명시적 예외·코드, 공통 처리는 `@RestControllerAdvice`. 예외를 삼키거나 성공으로 반환하지 않음 | 형식은 Bean Validation, 업무 규칙은 Service. 예상 가능한 업무 실패는 명시적 예외·코드, 공통 처리는 `@RestControllerAdvice`. 예외를 삼키거나 성공으로 반환하지 않음 | 확정 |
| C20 | DB 명명·변경 | 테이블·컬럼 snake_case, 테이블 단복수 통일. 스키마 변경 도구 또는 순번 SQL로 변경 이력·적용 순서 관리. 예: `v001_create_member.sql` → `v002_create_item.sql` → `v003_add_item_purchased_at.sql`. 적용된 v001·v002를 수정하지 않고 새 변경은 v003처럼 다음 번호 파일로 작성 | 테이블·컬럼 snake_case, 테이블 단복수 통일. 스키마 변경 도구 또는 순번 SQL로 변경 이력·적용 순서 관리. 예: `v001_create_member.sql` → `v002_create_item.sql` → `v003_add_item_purchased_at.sql`. 적용된 v001·v002를 수정하지 않고 새 변경은 v003처럼 다음 번호 파일로 작성 | 확정 |
| C21 | 시간 | 서버에서 일관된 시각으로 저장·비교하고 화면은 Asia/Seoul 표시 제안. DB 타입·Java 타입·API 시간 형식과 시간대 결정 | 서버에서 일관된 시각으로 저장·비교하고 화면은 Asia/Seoul 표시 제안. DB 타입·Java 타입·API 시간 형식과 시간대 결정 | 확정 |
| C22 | 인증·개인정보 | 비밀번호는 단방향 해시, 서버에서 권한·소유권 확인. 공개 사유와 관리자 메모 분리. 비밀번호·토큰·내부 메모를 일반 회원 응답에 포함하지 않음 | 비밀번호는 단방향 해시, 서버에서 권한·소유권 확인. 공개 사유와 관리자 메모 분리. 비밀번호·토큰·내부 메모를 일반 회원 응답에 포함하지 않음 | 확정 |
| C23 | 환경변수·로그 | 비밀값은 환경변수 등으로 주입, 예시 파일은 가짜 값만 사용. 비밀번호·토큰 로그 금지. 오류 추적에 필요한 식별자와 원인 기록 | 비밀값은 환경변수 등으로 주입, 예시 파일은 가짜 값만 사용. 비밀번호·토큰 로그 금지. 오류 추적에 필요한 식별자와 원인 기록 | 확정 |

### 오류 응답 예시

```json
{
  "code": "ITEM_NOT_AVAILABLE",
  "message": "현재 대여할 수 없는 물품입니다."
}
```

## 테스트·프런트엔드

| ID | 정할 항목 | 제안 | 팀 결정 | 상태 |
|---|---|---|---|---|
| C24 | 테스트 기준 | 업무 규칙은 단위 테스트, DB 정합성·동시성은 MySQL 통합 테스트. 동시 대여·타인 접근·중복 반납·취소 경합·연체 시간 경계 검증 | 미정 | 미정 |
| C25 | 테스트 이름·CI | 조건과 결과가 드러나는 이름 사용. PR에서 빌드·필수 테스트 자동 실행. 실행 명령은 빌드 도구 확정 후 README에 기록 | 미정 | 미정 |
| C26 | Vue 규칙 | Vue 사용 시 컴포넌트 이름·Composition API 사용 방식·Pinia 적용 범위·API 모듈 위치·ESLint/Prettier 설정 별도 통일. 서버 오류 code와 시간 표시 규칙 공유 | 미정 | 미정 |

## 공통 용어

| 업무 용어 | 코드 이름 제안 | 팀 결정 | 상태 |
|---|---|---|---|
| 물품 | Asset | Item | 확정 |
| 대여 | Rental | Rental | 확정 |
| 반납 신청 | ReturnRequest | ReturnRequest | 확정 |
| 반납 기한 | dueAt | dueAt | 확정 |
| 반납 완료 시각 | returnedAt | returnedAt | 확정 |
| 반납 신청 시각 | requestedAt | requestedAt | 확정 |
| 관리자 처리 시각 | processedAt | processedAt | 확정 |
| 이용 정지 | SUSPENDED | SUSPENDED | 확정 |

`returnedAt`이 관리자 완료 시각인지 별도 실물 접수 시각인지는 요구사항 정책에 맞춰 확정합니다. 반납 신청과 완료는 구분하고, 연체는 반납 기한으로 계산합니다.

## 포매터 결정 사항 (2026-12-09)

빌드 도구는 Maven, 포매터 설정 보관 위치는 pom.xml로 결정했다. 그 외 스택 버전은 별도 합의 대상이다. [설정 및 실행 안내](./maven-formatter.md)를 따른다. IDE 설정은 선택이며 Maven 결과를 최종 기준으로 한다.

## C20 — 순번 SQL 파일 예시

직접 순번 SQL을 관리하는 경우의 파일명 예시입니다. 특정 마이그레이션 도구의 파일명 규칙을 뜻하지 않으며, 도구를 도입하면 해당 도구의 규칙에 맞춥니다.

```text
db/migrations/
├── v001_create_member.sql
├── v002_create_item.sql
└── v003_add_item_purchased_at.sql
```

| 상황 | 처리 예시 |
|---|---|
| 처음 회원 테이블 생성 | v001_create_member.sql 작성 |
| 다음으로 물품 테이블 생성 | v002_create_item.sql 작성 |
| 이미 생성된 물품 테이블에 구입일 컬럼 추가 | 기존 v002 수정 대신 v003_add_item_purchased_at.sql에 ALTER TABLE 작성 |

이미 적용한 파일을 바꾸면 팀원의 DB마다 변경 내역이 달라질 수 있어 새 파일로 추가합니다. 수동 방식은 파일 번호만으로 자동 실행되지 않으므로 적용한 버전과 순서를 기록해야 합니다. 두 사람이 같은 다음 번호를 선택했다면 병합 전에 번호와 실행 순서를 조정합니다.
