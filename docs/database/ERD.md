# BILIM ERD v1

Item은 실물 한 개다. Member → Rental → ReturnRequest로 대여·신청 이력을 보존한다. ItemStatusHistory는 별도 테이블이다. 도전 기능의 대기열·배치 집계를 포함한다.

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
  rentals |o--o{ rental_queue : "rental_id"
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
