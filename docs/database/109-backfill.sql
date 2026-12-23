-- 선택한 ID 범위 안에서 공개 물품의 누락 언어만 추가한다.
-- 아래 NULL 두 곳을 검토한 시작·끝 ID로 바꿔 실행한다. 기본값은 0건이다.
SET @first_id = NULL, @last_id = NULL;
INSERT INTO item_translations (item_id, locale, source_version, state)
SELECT i.id, langs.locale, i.source_version, 'PENDING'
FROM items i
CROSS JOIN (
  SELECT 'ko' AS locale UNION ALL SELECT 'en' UNION ALL SELECT 'ja' UNION ALL SELECT 'zh-CN'
) langs
LEFT JOIN item_translations existing ON existing.item_id=i.id AND existing.locale=langs.locale
WHERE i.id BETWEEN @first_id AND @last_id
  AND i.status IN ('AVAILABLE','RENTED','REPAIR')
  AND langs.locale <> i.source_locale AND existing.item_id IS NULL;
SELECT ROW_COUNT() AS queued;
