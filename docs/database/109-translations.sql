-- 기존 원문 언어를 확인한 뒤 대상 DB에서 한 번만 적용
ALTER TABLE items
  ADD COLUMN source_locale VARCHAR(5) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ko',
  ADD COLUMN source_version BIGINT NOT NULL DEFAULT 1;
CREATE TABLE item_translations (
  item_id BIGINT UNSIGNED NOT NULL,
  locale VARCHAR(5) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  name VARCHAR(200) NULL,
  description TEXT NULL,
  source_version BIGINT NOT NULL,
  revision BIGINT NOT NULL DEFAULT 1,
  manual BOOLEAN NOT NULL DEFAULT FALSE,
  state ENUM('PENDING','READY','FAILED','REVIEW') NOT NULL,
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (item_id, locale),
  KEY ix_translation_work (state, updated_at),
  FOREIGN KEY (item_id) REFERENCES items(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
