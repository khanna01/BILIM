# API 접근 제어 가이드

[권한 구현 #3](https://github.com/khanna01/BILIM/issues/3) · MEM-04 · NFR-02 · NFR-07
| [토큰 전달과 갱신](AUTH.md) | [도메인 명세](../domain/DOMAIN_SPEC.md) | [팀 컨벤션 C16–C23](../collaboration/code-conventions.md)

## 새 API를 추가할 때

먼저 HTTP 메서드와 경로를 [SecurityConfig](../../backend/src/main/java/com/ssafy/bilim/global/config/SecurityConfig.java)의 규칙과 대조한다. 위에서부터 처음 일치하는 규칙이 적용된다.

| 구분 | 현재 규칙 | 비로그인 | MEMBER | ADMIN |
|---|---|---|---|---|
| 공개 | POST 회원가입·로그인·갱신·구글 로그인(GET 앱 ID 포함)·비밀번호 재설정(요청·처리), GET 물품·프로필 사진 파일(`/api/v1/item-images/*`, `/api/v1/profile-images/*`), Swagger 경로 | 허용 | 허용 | 허용 |
| 관리자 전용 | `/api/v1/admin/**` | 401 | 403 | 허용 |
| 회원 전용 대여 | `/api/v1/rentals/**` | 401 | 허용 | 403 |
| 회원 전용 챗봇 | `/api/v1/chat` | 401 | 허용 | 403 |
| 인증 공통 | 나머지 경로 | 401 | 허용 | 허용 |

허용은 URL 검사 통과를 뜻한다. ADMIN에 MEMBER 권한을 추가하지 않는다. 회원용 대여 조회와 관리자용 전체 조회는 각각 `/api/v1/rentals/{id}`, `/api/v1/admin/rentals/{id}`처럼 분리한다. 반납 신청과 취소도 [회원용 대여 경로](RENTAL.md)에 속하고, 번역 교정은 [관리자 물품 경로](ITEM.md)에 속한다.

**등록을 빠뜨린 경로에는 로그인한 두 역할 모두 접근할 수 있다.** 물품 등록·수정·폐기와 전체 상태 조회는 관리자 경로에 둔다. 일반 경로를 사용해야 한다면 해당 메서드와 경로를 공통 규칙보다 먼저 제한하고 반대 역할의 403을 테스트한다.

```java
// SecurityConfig의 기존 규칙
.requestMatchers(HttpMethod.POST, "/api/v1/members").permitAll()
.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
.requestMatchers("/api/v1/rentals/**", "/api/v1/chat").hasRole("MEMBER")
.anyRequest().authenticated()
```

- 공개 POST 경로는 `/api/v1/members`, `/api/v1/auth/login`, `/api/v1/auth/refresh`, `/api/v1/auth/google`, `/api/v1/auth/password-reset/request`, `/api/v1/auth/password-reset/confirm`이다. 로그아웃에는 인증이 필요하다.
- 공개 요청에도 Authorization 헤더가 있으면 필터가 검증한다. 갱신할 때는 헤더를 제거하고 JSON 본문의 Refresh Token으로 검증한다.
- 프론트와 서버의 Origin이 다르면 backend/.env의 `CORS_ALLOWED_ORIGINS`에 프론트 Origin을 쉼표로 구분해 넣는다. 경로와 마지막 슬래시는 제외한다. 빈 값이면 교차 출처를 허용하지 않는다.
- 현재 인증 쿠키 없이 Bearer 헤더와 JSON 본문을 사용해 CSRF를 비활성화했다. 쿠키 인증 도입 시 CSRF와 CORS credentials 정책을 함께 재검토한다.

## 인증 회원과 조회 대상 구분

인증 요청마다 JWT와 로그인 세션을 검증하고 DB에서 회원의 현재 역할을 조회한다. 따라서 관리자 권한을 회수하면 기존 Access Token으로 요청해도 다음 인증 요청부터 변경된 권한이 적용된다.

Controller에서는 `@AuthenticationPrincipal AuthenticatedMember member`로 인증 정보를 받는다. `AuthenticatedMember`는 Java record이므로 회원 ID는 `member.memberId()`, 세션 ID는 `member.sessionId()`, 역할은 `member.role()`로 읽는다. 요청 본문이나 쿼리로 받은 값으로 인증 정보를 덮어쓰지 않는다.

아래는 연동 예시다. DTO와 메서드 이름은 기능별로 정한다.

```java
@GetMapping("/api/v1/members/me")
public MemberResponse me(@AuthenticationPrincipal AuthenticatedMember member) {
    return memberService.getMyInfo(member.memberId());
}

@GetMapping("/api/v1/rentals/{rentalId}")
public RentalResponse detail(@PathVariable Long rentalId,
        @AuthenticationPrincipal AuthenticatedMember member) {
    return rentalService.getMine(rentalId, member.memberId());
}
```

### 대여 상세 조회 예시

Service에서 소유자를 비교하거나 조회 SQL에 인증 회원 ID를 함께 전달한다. 아래는 MyBatis 예시다. 두 인자는 Mapper에서 각각 `@Param("rentalId")`, `@Param("memberId")`로 지정한다.

```sql
SELECT id, item_id, rented_at, due_at
FROM rentals
WHERE id = #{rentalId} AND member_id = #{memberId}
```

```java
public RentalResponse getMine(Long rentalId, Long memberId) {
    Rental rental = rentalMapper.findMine(rentalId, memberId);
    if (rental == null) {
        throw new BusinessException(ErrorCode.RENTAL_NOT_FOUND);
    }
    return RentalResponse.from(rental);
}
```

**제안 정책**은 타인 소유와 미존재를 같은 404로 처리하는 것이었다. 실제 회원 대여 상세는 없는 대여에 `RENTAL_NOT_FOUND`(404), 타인 소유에 `FORBIDDEN`(403)으로 응답한다([ReturnRequestValidator](../../backend/src/main/java/com/ssafy/bilim/rental/service/ReturnRequestValidator.java)). [OwnershipTest](../../backend/src/test/java/com/ssafy/bilim/global/security/OwnershipTest.java)는 메모리 데이터로 Service 비교 방식을 보여 준다. 같은 기록을 소유자는 읽고 다른 회원은 소유자의 ID를 쿼리에 넣어도 읽지 못한다.

목록·건수 쿼리에도 소유자 조건을 적용한다. 변경은 트랜잭션 안에서 소유권과 현재 상태를 검사하고 갱신 결과를 확인한다. 관리자 조회는 별도 권한 경로와 조회 메서드를 사용한다. 회원 요청에서 memberId가 빠졌다고 전체 조회로 전환하지 않는다.

## 오류 처리와 세션 폐기

| 상태 | 처리 기준 |
|---|---|
| 401 | 토큰 누락·변조·만료, 세션 폐기, 탈퇴 회원. [인증 오류 코드](AUTH.md) 참조 |
| 403 | 인증된 사용자의 역할 부족. 공통 응답은 `{"code":"FORBIDDEN","message":"접근 권한이 없습니다."}` |
| 404 | 대상 없음. 개인 기록은 타인 소유도 같은 응답으로 처리하는 방안을 권장 |
| 409 | 이미 대여 중인 물품, 처리 완료된 신청 등 상태 충돌. 기능별 오류 코드 사용 |
| 500 | 인증 중 DB 연결 실패 등 서버 오류. 공통 오류 코드 `INTERNAL_SERVER_ERROR` 반환 |

JWT 필터는 인증 중 발생한 DB 예외를 `HandlerExceptionResolver`를 통해 `GlobalExceptionHandler`에 전달한다. 프론트엔드는 500 응답을 받았을 때 토큰을 갱신하거나 저장된 토큰을 삭제하지 않는다.

브라우저의 CORS 거절도 403일 수 있다. 역할 부족 응답과 구분한다. 업무 조건 실패를 토큰 갱신으로 처리하지 않는다.

비밀번호 변경·재설정·탈퇴 시 해당 변경과 같은 트랜잭션에서 `loginSessionService.revokeAllSessions(memberId)`를 호출한다. 재설정의 회원 ID는 검증된 일회용 토큰에서 얻는다. 일반 로그아웃은 현재 세션만 폐기한다. [세션 연동 가이드](AUTH.md#4-로그아웃과-전체-세션-폐기)

## NFR-07 기능별 검증 체크리스트

기능을 만들기 전에 정한 검증 항목이다. 기능 이슈에 해당 항목과 이 문서 링크를 복사하고 실제 API 테스트 결과를 기록하기로 했다. 공통 필터 테스트만으로 NFR-07 전체를 완료 처리하지 않는다. 기능은 모두 병합됐지만 아래 체크는 항목별로 채우지 않았다. 권한과 소유권을 확인한 결과는 [시험 문서](../test/README.md)와 각 통합 테스트에 있다.

- [ ] [물품 #7](https://github.com/khanna01/BILIM/issues/7) — MEMBER의 등록·수정·폐기·관리자 조회를 차단하고 회원 조회에서 LOST·DISPOSED와 내부 사유를 숨긴다.
- [ ] 대여 — ADMIN 직접 호출을 거절한다. 정지·실시간 연체·물품 상태·오픈 시각·대기열 우선권을 서버에서 재검사하고 중복 대여는 한 건만 성공하는지 확인한다.
- [ ] 대여·반납 기록 — 두 회원으로 목록·상세·변경을 검증한다. 타인 ID를 보내도 데이터와 건수가 노출되지 않고 상태가 바뀌지 않아야 한다.
- [ ] 반납 신청 — 본인 미종료 대여만 허용한다. 정지·연체 회원의 반납은 허용한다. PENDING 중복, 관리자 완료, 분실 시 자동 반려, 본인 취소 권한과 상태 전이를 검사한다.
- [ ] 시각 오픈 대기열 — 오픈 전 우회와 타인 결과 조회를 차단한다. 동일 회원의 중복 WAITING, 순번, 처리 직전 자격·물품 상태 재검사를 검증한다.
- [ ] [회원 #23](https://github.com/khanna01/BILIM/issues/23) — 내 정보의 신원 조작과 탈퇴 후 접근을 거절한다. 비밀번호 변경·재설정·탈퇴 후 모든 기기의 기존 토큰을 거절한다. 내 정보와 비밀번호 변경은 [MyInfoIntegrationTest](../../backend/src/test/java/com/ssafy/bilim/member/MyInfoIntegrationTest.java)에서, 탈퇴는 [WithdrawalIntegrationTest](../../backend/src/test/java/com/ssafy/bilim/member/WithdrawalIntegrationTest.java)에서 확인했다. 재설정은 [PasswordResetIntegrationTest](../../backend/src/test/java/com/ssafy/bilim/auth/PasswordResetIntegrationTest.java)에서 확인했다. 이용 정지·해제의 관리자 전용 접근은 [MemberStatusIntegrationTest](../../backend/src/test/java/com/ssafy/bilim/member/MemberStatusIntegrationTest.java)에서 확인했다.

