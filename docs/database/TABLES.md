# BILIM 테이블 정의서 v1

MySQL 8.4 목표, 모든 DATETIME(6)은 UTC. PK/FK/UNIQUE/CHECK 및 기본값은 아래와 같다. FK는 RESTRICT이며 서버 트랜잭션 규칙은 TRANSACTIONS.md가 담당한다.

## members — 회원

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| email | `VARCHAR(254) NOT NULL` | 로그인 이메일; trim 및 소문자 정규화 후 저장 |
| password_hash | `VARCHAR(255) NULL` | 단방향 비밀번호 해시; 소셜 전용 계정은 NULL |
| name | `VARCHAR(100) NOT NULL` | 회원 이름 |
| profile_image_key | `VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NULL` | 프로필 사진의 저장소 객체 키; 사진이 없거나 탈퇴하면 NULL |
| role | `VARCHAR(16) NOT NULL DEFAULT 'MEMBER'` | MEMBER / ADMIN |
| status | `VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'` | ACTIVE / SUSPENDED / WITHDRAWN |
| withdrawn_at | `DATETIME(6) NULL` | 탈퇴 처리 시각 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |
| updated_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)` | 마지막 수정 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
UNIQUE KEY uq_members_email (email)
UNIQUE KEY uq_members_profile_image (profile_image_key)
KEY ix_members_name (name)
CONSTRAINT ck_members_role CHECK (role IN ('MEMBER','ADMIN'))
CONSTRAINT ck_members_status CHECK (status IN ('ACTIVE','SUSPENDED','WITHDRAWN'))
CONSTRAINT ck_members_withdrawal CHECK ((status = 'WITHDRAWN' AND withdrawn_at IS NOT NULL) OR (status <> 'WITHDRAWN' AND withdrawn_at IS NULL))
```

## oauth_identities — 소셜 계정 연결

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| member_id | `BIGINT UNSIGNED NOT NULL` | 연결된 회원 |
| provider | `VARCHAR(16) NOT NULL` | KAKAO / GITHUB / GOOGLE |
| provider_subject | `VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL` | 제공자의 변경되지 않는 사용자 ID |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_oauth_subject (provider, provider_subject)
UNIQUE KEY uq_oauth_member_provider (member_id, provider)
CONSTRAINT ck_oauth_provider CHECK (provider IN ('KAKAO','GITHUB','GOOGLE'))
```

## refresh_sessions — 로그인 세션

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| member_id | `BIGINT UNSIGNED NOT NULL` | 로그인 회원 |
| token_hash | `BINARY(32) NOT NULL` | 고엔트로피 refresh 토큰 SHA-256 해시 |
| expires_at | `DATETIME(6) NOT NULL` | 현재 refresh 토큰 만료 |
| revoked_at | `DATETIME(6) NULL` | 로그아웃/강제 폐기 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |
| updated_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)` | 마지막 수정 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_refresh_hash (token_hash)
KEY ix_refresh_member (member_id, revoked_at)
KEY ix_refresh_expiry (expires_at)
CONSTRAINT ck_refresh_expiry CHECK (expires_at > created_at)
```

## password_reset_tokens — 비밀번호 재설정

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| member_id | `BIGINT UNSIGNED NOT NULL` | 대상 회원 |
| token_hash | `BINARY(32) NOT NULL` | 고엔트로피 재설정 토큰 SHA-256 해시 |
| expires_at | `DATETIME(6) NOT NULL` | 만료 시각 |
| used_at | `DATETIME(6) NULL` | 소비 또는 무효화 시각 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_reset_hash (token_hash)
KEY ix_reset_member (member_id, used_at)
KEY ix_reset_expiry (expires_at)
CONSTRAINT ck_reset_expiry CHECK (expires_at > created_at)
```

## member_status_history — 회원 이용 상태 이력

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| member_id | `BIGINT UNSIGNED NOT NULL` | 대상 회원 |
| from_status | `VARCHAR(16) NOT NULL` | 변경 전 상태 |
| to_status | `VARCHAR(16) NOT NULL` | 변경 후 상태 |
| reason | `VARCHAR(1000) NOT NULL` | 관리자 내부 사유; 회원 응답에 포함하지 않음 |
| actor_id | `BIGINT UNSIGNED NOT NULL` | 처리자; 탈퇴는 본인 가능 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (actor_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
KEY ix_member_history (member_id, created_at)
CONSTRAINT ck_member_history_states CHECK (from_status IN ('ACTIVE','SUSPENDED','WITHDRAWN') AND to_status IN ('ACTIVE','SUSPENDED','WITHDRAWN') AND from_status <> to_status)
```

## items — 개별 물품

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| name | `VARCHAR(200) NOT NULL` | 실물 물품명 |
| category_name | `VARCHAR(100) NULL` | 선택 분류명; 미선택은 NULL, 화면에는 미분류 표시 |
| description | `TEXT NULL` | 실물 설명 |
| available_from | `DATETIME(6) NULL` | 시각 오픈 시각 UTC; NULL은 즉시 공개 대여 |
| management_code | `VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL` | 중복 불가 관리번호; trim 및 대문자 정규화; 변경 금지 |
| status | `VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE'` | AVAILABLE / RENTED / REPAIR / LOST / DISPOSED |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |
| updated_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)` | 마지막 수정 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
UNIQUE KEY uq_management_code (management_code)
KEY ix_items_search (category_name, status, id)
KEY ix_items_name (name)
KEY ix_items_open (available_from, status, id)
KEY ix_items_status (status, id)
CONSTRAINT ck_item_status CHECK (status IN ('AVAILABLE','RENTED','REPAIR','LOST','DISPOSED'))
```

## item_images — 물품 사진

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| item_id | `BIGINT UNSIGNED NOT NULL` | 대상 실물 |
| storage_key | `VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL` | 저장소의 불변 객체 키; 공개 URL이나 서명 URL 아님 |
| position | `TINYINT UNSIGNED NOT NULL` | 1~5 슬롯; 가장 작은 값이 대표 이미지 |
| mime_type | `VARCHAR(64) NOT NULL` | 서버에서 확인한 MIME |
| byte_size | `BIGINT UNSIGNED NOT NULL` | 파일 바이트 수 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_image_slot (item_id, position)
UNIQUE KEY uq_image_key (storage_key)
CONSTRAINT ck_image_position CHECK (position BETWEEN 1 AND 5)
CONSTRAINT ck_image_bytes CHECK (byte_size BETWEEN 1 AND 5242880)
CONSTRAINT ck_image_mime CHECK (mime_type IN ('image/jpeg','image/png'))
```

## rentals — 대여

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| member_id | `BIGINT UNSIGNED NOT NULL` | 대여자 |
| item_id | `BIGINT UNSIGNED NOT NULL` | 대여 실물 |
| rental_days | `SMALLINT UNSIGNED NOT NULL` | 선택 기간 스냅샷 |
| item_name_snapshot | `VARCHAR(200) NOT NULL` | 대여 당시 물품명 |
| management_code_snapshot | `VARCHAR(64) NOT NULL` | 대여 당시 관리번호 |
| rented_at | `DATETIME(6) NOT NULL` | 서버가 결정한 대여 시각 UTC |
| due_at | `DATETIME(6) NOT NULL` | 서버가 계산한 확정 기한; 이후 변경 금지 |
| returned_at | `DATETIME(6) NULL` | 관리자 확인 완료 시각; NULL은 대여 미종료 |
| return_effective_at | `DATETIME(6) NULL` | 완료된 신청의 requested_at; 반납 인정 시각 |
| active_item_id | `BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN returned_at IS NULL THEN item_id ELSE NULL END) STORED` | 자동 생성; 미종료 대여만 물품 ID를 가짐 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_rental_active_item (active_item_id)
KEY ix_rental_member (member_id, returned_at, due_at)
KEY ix_rental_overdue (returned_at, due_at, member_id)
KEY ix_rental_item_history (item_id, rented_at)
KEY ix_rental_period (rented_at, item_id)
KEY ix_rental_returned (returned_at)
KEY ix_rental_effective (return_effective_at)
CONSTRAINT ck_rental_days CHECK (rental_days BETWEEN 1 AND 7)
CONSTRAINT ck_rental_times CHECK (due_at = TIMESTAMPADD(DAY, rental_days, rented_at) AND ((returned_at IS NULL AND return_effective_at IS NULL) OR (returned_at IS NOT NULL AND return_effective_at IS NOT NULL AND return_effective_at >= rented_at AND returned_at >= return_effective_at)))
```

## return_requests — 반납 신청과 처리

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| rental_id | `BIGINT UNSIGNED NOT NULL` | 어느 대여에 대한 신청인지 |
| status | `VARCHAR(16) NOT NULL DEFAULT 'PENDING'` | PENDING / COMPLETED / REJECTED / CANCELLED |
| member_message | `VARCHAR(1000) NULL` | 회원 전달 사항 |
| requested_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 신청 시각 |
| resolved_at | `DATETIME(6) NULL` | 완료/반려/취소 시각 |
| resolved_by | `BIGINT UNSIGNED NULL` | 완료/반려는 관리자, 취소는 본인 |
| public_reason | `VARCHAR(1000) NULL` | 반려 사유; 회원 공개 |
| pending_rental_id | `BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN rental_id ELSE NULL END) STORED` | 대여별 대기 신청 최대 1건 |
| completed_rental_id | `BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status = 'COMPLETED' THEN rental_id ELSE NULL END) STORED` | 대여별 완료 신청 최대 1건 |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (rental_id) REFERENCES rentals(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (resolved_by) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_request_pending (pending_rental_id)
UNIQUE KEY uq_request_completed (completed_rental_id)
KEY ix_request_queue (status, requested_at)
KEY ix_request_history (rental_id, requested_at)
CONSTRAINT ck_request_status CHECK (status IN ('PENDING','COMPLETED','REJECTED','CANCELLED'))
CONSTRAINT ck_request_resolution CHECK ((status = 'PENDING' AND resolved_at IS NULL AND resolved_by IS NULL) OR (status <> 'PENDING' AND resolved_at IS NOT NULL AND resolved_by IS NOT NULL AND resolved_at >= requested_at))
CONSTRAINT ck_request_reason CHECK (status <> 'REJECTED' OR (public_reason IS NOT NULL AND CHAR_LENGTH(TRIM(public_reason)) > 0))
```

## return_admin_notes — 반납 관리자 내부 메모

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| return_request_id | `BIGINT UNSIGNED NOT NULL` | 대상 신청 |
| author_id | `BIGINT UNSIGNED NOT NULL` | 작성 관리자 |
| body | `TEXT NOT NULL` | 관리자 전용 메모; 추가 기록 방식 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (return_request_id) REFERENCES return_requests(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (author_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
KEY ix_admin_notes_request (return_request_id, created_at)
```

## item_status_history — 물품 상태 이력

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 내부 식별자; 변경하지 않음 |
| item_id | `BIGINT UNSIGNED NOT NULL` | 대상 실물 |
| from_status | `VARCHAR(16) NULL` | 등록 시 NULL |
| to_status | `VARCHAR(16) NOT NULL` | 변경 후 상태 |
| reason | `VARCHAR(1000) NOT NULL` | 변경 사유; 관리자 전용 |
| actor_id | `BIGINT UNSIGNED NOT NULL` | 변경을 수행한 회원/관리자 |
| rental_id | `BIGINT UNSIGNED NULL` | 대여·반납에 의한 변경일 때 관련 대여 |
| created_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (actor_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (rental_id) REFERENCES rentals(id) ON DELETE RESTRICT ON UPDATE RESTRICT
KEY ix_item_history (item_id, created_at)
CONSTRAINT ck_item_history_states CHECK (to_status IN ('AVAILABLE','RENTED','REPAIR','LOST','DISPOSED') AND (from_status IS NULL OR (from_status IN ('AVAILABLE','RENTED','REPAIR','LOST','DISPOSED') AND from_status <> to_status)))
```

## rental_queue — 시각 오픈 대여 대기열

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 대기열 순번 PK; 물품 잠금 후 발급 |
| item_id | `BIGINT UNSIGNED NOT NULL` | 대상 실물 |
| member_id | `BIGINT UNSIGNED NOT NULL` | 대여 요청 회원 |
| rental_days | `SMALLINT UNSIGNED NOT NULL` | 선택 기간 1~7일 |
| status | `VARCHAR(16) NOT NULL DEFAULT 'WAITING'` | WAITING / SUCCEEDED / FAILED |
| rental_id | `BIGINT UNSIGNED NULL` | 성공 대여 |
| result_code | `VARCHAR(64) NULL` | 성공 또는 실패 사유 코드 |
| requested_at | `DATETIME(6) NOT NULL` | 서버 접수 시각 |
| processed_at | `DATETIME(6) NULL` | 처리 완료 시각 |
| active_member_id | `BIGINT UNSIGNED GENERATED ALWAYS AS (CASE WHEN status = 'WAITING' THEN member_id ELSE NULL END) STORED` | 실물별 회원 중복 대기 방지 |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (member_id) REFERENCES members(id) ON DELETE RESTRICT ON UPDATE RESTRICT
FOREIGN KEY (rental_id) REFERENCES rentals(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_queue_wait (item_id, active_member_id)
UNIQUE KEY uq_queue_rental (rental_id)
KEY ix_queue_worker (status, item_id, id)
CONSTRAINT ck_queue_days CHECK (rental_days BETWEEN 1 AND 7)
CONSTRAINT ck_queue_status CHECK (status IN ('WAITING','SUCCEEDED','FAILED'))
CONSTRAINT ck_queue_result CHECK ((status = 'WAITING' AND processed_at IS NULL AND rental_id IS NULL AND result_code IS NULL) OR (status = 'SUCCEEDED' AND processed_at IS NOT NULL AND rental_id IS NOT NULL AND result_code IS NOT NULL) OR (status = 'FAILED' AND processed_at IS NOT NULL AND rental_id IS NULL AND result_code IS NOT NULL))
CONSTRAINT ck_queue_time CHECK (processed_at IS NULL OR processed_at >= requested_at)
```

## rental_attention_snapshots — 연체 및 반납 임박 배치 스냅샷

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| id | `BIGINT UNSIGNED NOT NULL AUTO_INCREMENT` | 집계 행 식별자 |
| snapshot_at | `DATETIME(6) NOT NULL` | 배치의 고정 기준시각 UTC |
| rental_id | `BIGINT UNSIGNED NOT NULL` | 대상 대여 |
| attention_type | `VARCHAR(16) NOT NULL` | OVERDUE / DUE_SOON |
| due_at_snapshot | `DATETIME(6) NOT NULL` | 집계 당시 확정 기한 |
| evaluated_at | `DATETIME(6) NOT NULL` | 신청이 있으면 신청 시각 아니면 집계 기준시각 |
| generated_at | `DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` | 생성 시각 |

제약·인덱스:

```sql
PRIMARY KEY (id)
FOREIGN KEY (rental_id) REFERENCES rentals(id) ON DELETE RESTRICT ON UPDATE RESTRICT
UNIQUE KEY uq_attention_run (snapshot_at, rental_id)
KEY ix_attention_type (snapshot_at, attention_type)
CONSTRAINT ck_attention_type CHECK (attention_type IN ('OVERDUE','DUE_SOON'))
```

## daily_rental_statistics — 일별 대여 반납 통계

| 컬럼 | 타입·NULL·기본값 | 의미 |
|---|---|---|
| stat_date | `DATE NOT NULL` | 한국 날짜 PK |
| rental_count | `BIGINT UNSIGNED NOT NULL` | 해당 날짜의 대여 시작 건수 |
| return_count | `BIGINT UNSIGNED NOT NULL` | 해당 날짜의 관리자 반납 완료 건수 |
| late_return_count | `BIGINT UNSIGNED NOT NULL` | 해당 날짜 완료 중 신청 시각이 기한을 초과한 건수 |
| calculated_at | `DATETIME(6) NOT NULL` | 집계 시각 UTC |

제약·인덱스:

```sql
PRIMARY KEY (stat_date)
CONSTRAINT ck_daily_late CHECK (late_return_count <= return_count)
```

