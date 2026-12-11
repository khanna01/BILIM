# 요구사항 → DB·구현 대응표 v1

필수·도전은 모두 개발 범위다. DDL은 구현 완료가 아니다.

| ID | 우선 | 구현 위치 |
|---|---|---|
| ADM-01 | 🔴 필수 | 도메인 원본 조회 |
| ADM-02 | 🔴 필수 | 도메인 원본 조회 |
| ADM-03 | 🔴 필수 | 도메인 원본 조회 |
| ADM-04 | 🔴 필수 | 도메인 원본 조회 |
| ADM-05 | 🔴 필수 | 도메인 원본 조회 |
| ADM-06 | 🔴 필수 | 도메인 원본 조회 |
| ADM-07 | 🔴 필수 | 도메인 원본 조회 |
| ADM-08 | 🔴 필수 | 도메인 원본 조회 |
| ADM-09 | 🔴 필수 | 도메인 원본 조회 |
| ADM-10 | 🔴 필수 | 도메인 원본 조회 |
| ADM-11 | 🟡 추가 | 도메인 원본 조회 |
| ADM-12 | 🔵 도전 | rental_attention_snapshots + Spring Batch |
| ADM-13 | 🔵 도전 | daily_rental_statistics + Spring Batch |
| ITM-01 | 🔴 필수 | items / item_images / item_status_history |
| ITM-02 | 🔴 필수 | items / item_images / item_status_history |
| ITM-03 | 🔴 필수 | items / item_images / item_status_history |
| ITM-04 | 🔴 필수 | items / item_images / item_status_history |
| ITM-05 | 🔴 필수 | items / item_images / item_status_history |
| ITM-06 | 🔴 필수 | items / item_images / item_status_history |
| ITM-07 | ⚫ 제외 | 현재 제외 |
| ITM-08 | 🔴 필수 | 임시 이미지 → AI 검토 → items / item_images |
| ITM-09 | 🔴 필수 | items / item_images / item_status_history |
| ITM-10 | 🔴 필수 | items / item_images / item_status_history |
| ITM-11 | ⚫ 제외 | 현재 제외 |
| MEM-01 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-02 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-03 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-04 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-05 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-06 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-07 | 🟡 추가 | oauth_identities (추가) |
| MEM-08 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-09 | 🔴 필수 | members / refresh_sessions / password_reset_tokens |
| MEM-10 | 🔴 필수 | members.WITHDRAWN + 세션/토큰/대기열 무효화 |
| MEM-11 | 🟡 추가 | member_status_history (추가 화면) |
| MEM-12 | ⚫ 제외 | 현재 제외 |
| NFR-01 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-02 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-03 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-04 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-05 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-06 | 🔵 도전 | 서버·DB·UI·운영 공통 |
| NFR-07 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-08 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-09 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-10 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-11 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-12 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-13 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-14 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| NFR-15 | 🔴 필수 | 서버·DB·UI·운영 공통 |
| RNT-01 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-02 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-03 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-04 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-05 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-06 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-07 | ⚫ 제외 | 현재 제외 |
| RNT-08 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-09 | 🔵 도전 | items.available_from / rental_queue |
| RNT-10 | ⚫ 제외 | 현재 제외 |
| RNT-11 | ⚫ 제외 | 현재 제외 |
| RNT-12 | ⚫ 제외 | 현재 제외 |
| RNT-13 | 🔴 필수 | rentals / return_requests / return_admin_notes |
| RNT-14 | 🟡 추가 | rentals / return_requests / return_admin_notes |
| RNT-15 | 🟡 추가 | rentals / return_requests / return_admin_notes |
| RNT-16 | ⚫ 제외 | 현재 제외 |
| RNT-17 | 🔴 필수 | rentals / return_requests / return_admin_notes |
