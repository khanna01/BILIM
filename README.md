# 빌림(BILIM)

**공용 물품 대여·반납 관리 서비스**

회원이 공용 물품을 직접 대여하고 반납을 신청하면, 관리자가 실물을 확인하여 반납을 완료하는 웹 서비스입니다.

## 주요 기능

- **회원:** 회원가입·로그인, 물품 검색·대여, 반납 신청, 내 대여 이력 조회, 사용법 안내와 물품 추천 챗봇
- **관리자:** 물품 등록·관리, 반납 확인, 대여·연체·회원 현황 관리

## 기술 스택

| 구분 | 기술 |
|---|---|
| Backend | Java 21, Spring Boot 4.1.3, Spring Security, Spring Batch 6.0.6, MyBatis, Maven |
| Frontend | JavaScript, Vue, Vue Router, Pinia, Axios, Vite |
| Database | MySQL |

## 실행

Docker로 화면·API·DB를 한 번에 띄우는 방법은 [배포 문서](docs/deploy/README.md)에 있습니다.

연체·반납 임박 정기 집계는 기본적으로 꺼져 있습니다. [배치 실행·검증 가이드](docs/test/RENTAL_ATTENTION.md)에서 DB 준비, 서버 설정, 관리자 API 확인 방법을 볼 수 있습니다.
