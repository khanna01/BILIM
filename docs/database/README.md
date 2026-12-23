# BILIM DB 설계

2026년 12월 23일 기준이다. 빈 개발 DB에는 [업무 스키마 15개](schema.sql), [Spring Batch 메타데이터 9개](spring-batch-mysql.sql)를 순서대로 적용한다. 기존 DB 변경 SQL은 아래에서 구분한다.

## 산출물

- [테이블 정의서](TABLES.md) · [관계도](ERD.md) · [Mermaid 원본](erd.mmd)
- [트랜잭션·동시성 규칙](TRANSACTIONS.md) · [요구사항 68개와 구현 대응](REQUIREMENTS.md) · [도메인 명세](../domain/DOMAIN_SPEC.md)
- [검증 결과 및 범위](../test/README.md)

## 핵심 결정

1. items 한 행 = 실물 한 개. management_code만 업무 식별자로 사용하며 유일·변경 불가. 내부 id는 별도로 유지한다.
2. 기존 종류 items와 실물 assets를 통합했다. categories는 제거하고 category_name은 고정 목록에서 선택 입력하며 미선택 시 NULL로 저장한다. 화면에는 미분류로 표시하고 전체 목록에 포함한다. 분류 관리·분류번호는 없다.
3. 위치·반납 장소·수량·최대 기간 필드는 제거했다. rental_days는 모든 물품 1~7일, 1일=24시간이다.
4. 회원 목록·상세의 대상은 회원용 **물품** 목록·상세를 뜻한다. AVAILABLE/RENTED/REPAIR를 보여주고 세 상태 필터를 제공한다.
5. 반납 신청과 대여 종료는 다르다. 기한 내 유효 신청이면 연체가 아니지만 관리자 확인 전에는 해당 실물 재대여·회원 탈퇴 불가다.
6. returned_at은 관리자 완료, return_effective_at은 완료된 신청 시각이다. 대기 중 인정 시각은 PENDING 신청에서 조회한다. 취소·반려는 인정 효력을 제거한다.
7. 대여 중 분실은 LOST로 바꾸고 미종료 대여를 유지한다. 대기 신청은 자동 반려한다. 되찾으면 관리자가 RENTED로 복원하고, 회원이 다시 신청하면 관리자가 실물을 확인해 AVAILABLE 또는 REPAIR로 바꾼다.
8. 관리자 물품 상세의 대여 이력과 상태 변경 이력은 서로 다른 테이블·영역이다. 상태 전환과 이력 추가는 원자적이다.
9. 일반 회원은 미반납 건이 없을 때 탈퇴할 수 있다. 관리자 본인 탈퇴와 관리자에 의한 회원 삭제는 막는다. 동시 로그인을 허용하며 탈퇴·비밀번호 변경·재설정 시 모든 세션을 폐기한다.
10. JPG/PNG, 0~5장, 올리는 파일은 장당 20MB, 저장하는 파일(`byte_size`)은 장당 5MB(5,242,880바이트), 로컬 영속 파일 저장. 미첨부는 UI 기본 이미지.
11. `items.available_from`과 `rental_queue`로 시각 오픈 접수와 결과를 보존한다. `rental_attention_snapshots`는 연체와 반납 임박 집계에 쓴다.

## 기획과 구현의 차이

- 소셜 로그인은 Google에 한해 `oauth_identities`로 연결한다. 관리자는 정지·해제 사유를 `member_status_history`에 남긴다.
- 회원의 반납 신청 취소와 재신청을 지원한다. 관리자 일반 반려는 제공하지 않는다. 분실 시 공개 문구와 관리자 내부 사유는 별도로 기록한다.
- 미대여 물품도 행을 삭제하지 않고 폐기로 남긴다. 사진 삭제는 별도 기능이다.
- ADM-12는 연체·반납 임박 배치와 관리자 조회를 제공한다. ADM-13의 `daily_rental_statistics`는 테이블만 있으며 일별 실행·관리자 표는 구현하지 않았다.
- 원문은 `items`에 두고 물품별·언어별 번역은 `item_translations`에 둔다. 회원에게는 현재 버전의 READY 번역만 노출한다.

## 저장·서비스 경계

DB는 FK, 관리번호·이메일 유일성, 실물별 미종료 1건, 대여별 대기/완료 1건, 사진 5슬롯, 허용 상태·기한 관계를 보장한다. 서버는 역할·본인 권한과 상태 전이를 검사하고 여러 테이블의 변경을 한 트랜잭션에서 처리한다. 분류 9개는 화면과 AI 초안의 기준이다. 직접 등록·수정 API는 분류명 길이를 제한하지만 고정 목록에 속하는지 검사하지 않는다. 물품 번역의 삭제 연쇄 규칙을 제외한 FK는 RESTRICT다.

입력 제한은 [회원](../api/MEMBER.md)과 [물품 API](../api/ITEM.md), 토큰 수명은 [인증](../api/AUTH.md)을 따른다. VARCHAR 길이는 저장 용량이다.

## 빈 DB와 기존 DB

- 새 DB는 [실행 안내](../../README.md)를 따른다. `schema.sql`에 DB 이름 `bilim`이 명시되어 있으므로 기존 DB를 공유하지 않는다. DDL에 관리자 계정이 없다. 별도로 관리자를 생성한다.
- 번역 도입 전 스키마를 갱신할 때만 백업과 원문 언어를 확인한 뒤 [109-translations.sql](109-translations.sql)을 한 번 적용한다. 새 DB에 적용하면 열과 테이블이 중복된다.
- 기존 공개 물품의 번역은 선택 사항이다. [109-backfill.sql](109-backfill.sql)은 기본 범위가 NULL이라 0건이며, 검토한 ID 구간의 원문 외 누락 언어만 PENDING으로 추가한다. 실제 호출 비용은 [번역 설정](../api/ITEM.md#기존-db-적용)을 확인한다.

## Spring Batch 메타데이터 준비 (ADM-12)

기본 업무 스키마를 준비한 뒤 새 DB 또는 아직 BATCH_*가 없는 기존 DB에 아래 명령을 한 번 실행한다.
프로젝트 루트에서 실행하며 DB명과 계정은 환경에 맞춘다. 기존 DB에 schema.sql을 다시 실행하지 않는다.

```sh
mysql -u USER -p bilim < docs/database/spring-batch-mysql.sql
```

spring-batch-mysql.sql은 Spring Batch Core 6.0.6의 org/springframework/batch/core/schema-mysql.sql 원본이다.
버전 변경 시 공식 마이그레이션 SQL을 확인한다. CI는 테스트 DB에 별도로 적용한다.
애플리케이션 시작 시 스키마 생성과 Job 자동 실행은 꺼져 있다. 스케줄 설정 예시는 backend/.env.example에 있다.

집계 서비스는 UTC 기준시각과 양의 임박 기간(시간)을 받는다. 과거 회차를 교체할 때는 대여 시작·종료,
신청·처리 시각으로 그 시점의 대기 신청을 판별한다. 처리 시각이 기준시각과 같으면 이미 처리된 신청이다.
대상이 0건이면 해당 회차의 행은 남지 않으므로 최신 성공 회차는 스냅샷 행의 최댓값으로 판단하지 않는다.
