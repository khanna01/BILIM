# BILIM ERD

물품 하나는 실물 한 개다. 회원별 대여와 반납 신청은 이력을 보존하고, 물품 상태 변경은 별도 행에 남긴다. 이 그림은 [업무 테이블 15개](schema.sql)를 다룬다. [Spring Batch 메타데이터 9개](spring-batch-mysql.sql)는 별도다.

- 원문 언어와 버전은 `items`에 둔다. 물품 하나에 번역본을 여러 개 둘 수 있고, 언어별로 한 행만 허용한다.
- 즉시 대여는 대기열을 거치지 않는다. 접수 한 건과 확정 대여 한 건은 양쪽 모두 최대 한 건씩 연결된다(`uq_queue_rental`).
- 연체·반납 임박 집계는 `rental_attention_snapshots`를 쓴다. 별도 일별 통계는 테이블만 정의했다.

[열과 제약 조건](TABLES.md) · [저장 순서](TRANSACTIONS.md) · [Mermaid 원본](erd.mmd)

```mermaid
erDiagram
  members {
    BIGINT id PK
    VARCHAR email
    VARCHAR password_hash
    VARCHAR name
    VARCHAR profile_image_key
    VARCHAR role
    VARCHAR status
    DATETIME withdrawn_at
    DATETIME created_at
    DATETIME updated_at
  }
  oauth_identities {
    BIGINT id PK
    BIGINT member_id FK
    VARCHAR provider
    VARCHAR provider_subject
    DATETIME created_at
  }
  members ||--o{ oauth_identities : "member_id"
  refresh_sessions {
    BIGINT id PK
    BIGINT member_id FK
    BINARY token_hash
    DATETIME expires_at
    DATETIME revoked_at
    DATETIME created_at
    DATETIME updated_at
  }
  members ||--o{ refresh_sessions : "member_id"
  password_reset_tokens {
    BIGINT id PK
    BIGINT member_id FK
    BINARY token_hash
    DATETIME expires_at
    DATETIME used_at
    DATETIME created_at
  }
  members ||--o{ password_reset_tokens : "member_id"
  member_status_history {
    BIGINT id PK
    BIGINT member_id FK
    VARCHAR from_status
    VARCHAR to_status
    VARCHAR reason
    BIGINT actor_id FK
    DATETIME created_at
  }
  members ||--o{ member_status_history : "member_id"
  members ||--o{ member_status_history : "actor_id"
  items {
    VARCHAR source_locale
    BIGINT source_version
    BIGINT id PK
    VARCHAR name
    VARCHAR category_name
    TEXT description
    DATETIME available_from
    VARCHAR management_code
    VARCHAR status
    DATETIME created_at
    DATETIME updated_at
  }
  item_translations {
    BIGINT item_id PK, FK
    VARCHAR locale PK
    VARCHAR name
    TEXT description
    BIGINT source_version
    BIGINT revision
    BOOLEAN manual
    ENUM state
    DATETIME updated_at
  }
  items ||--o{ item_translations : "item_id"
  item_images {
    BIGINT id PK
    BIGINT item_id FK
    VARCHAR storage_key
    TINYINT position
    VARCHAR mime_type
    BIGINT byte_size
    DATETIME created_at
  }
  items ||--o{ item_images : "item_id"
  rentals {
    BIGINT id PK
    BIGINT member_id FK
    BIGINT item_id FK
    SMALLINT rental_days
    VARCHAR item_name_snapshot
    VARCHAR management_code_snapshot
    DATETIME rented_at
    DATETIME due_at
    DATETIME returned_at
    DATETIME return_effective_at
    BIGINT active_item_id
    DATETIME created_at
  }
  members ||--o{ rentals : "member_id"
  items ||--o{ rentals : "item_id"
  return_requests {
    BIGINT id PK
    BIGINT rental_id FK
    VARCHAR status
    VARCHAR member_message
    DATETIME requested_at
    DATETIME resolved_at
    BIGINT resolved_by FK
    VARCHAR public_reason
    BIGINT pending_rental_id
    BIGINT completed_rental_id
  }
  rentals ||--o{ return_requests : "rental_id"
  members |o--o{ return_requests : "resolved_by"
  return_admin_notes {
    BIGINT id PK
    BIGINT return_request_id FK
    BIGINT author_id FK
    TEXT body
    DATETIME created_at
  }
  return_requests ||--o{ return_admin_notes : "return_request_id"
  members ||--o{ return_admin_notes : "author_id"
  item_status_history {
    BIGINT id PK
    BIGINT item_id FK
    VARCHAR from_status
    VARCHAR to_status
    VARCHAR reason
    BIGINT actor_id FK
    BIGINT rental_id FK
    DATETIME created_at
  }
  items ||--o{ item_status_history : "item_id"
  members ||--o{ item_status_history : "actor_id"
  rentals |o--o{ item_status_history : "rental_id"
  rental_queue {
    BIGINT id PK
    BIGINT item_id FK
    BIGINT member_id FK
    SMALLINT rental_days
    VARCHAR status
    BIGINT rental_id FK
    VARCHAR result_code
    DATETIME requested_at
    DATETIME processed_at
    BIGINT active_member_id
  }
  items ||--o{ rental_queue : "item_id"
  members ||--o{ rental_queue : "member_id"
  rentals |o--o| rental_queue : "rental_id"
  rental_attention_snapshots {
    BIGINT id PK
    DATETIME snapshot_at
    BIGINT rental_id FK
    VARCHAR attention_type
    DATETIME due_at_snapshot
    DATETIME evaluated_at
    DATETIME generated_at
  }
  rentals ||--o{ rental_attention_snapshots : "rental_id"
  daily_rental_statistics {
    DATE stat_date PK
    BIGINT rental_count
    BIGINT return_count
    BIGINT late_return_count
    DATETIME calculated_at
  }
```
