# 프런트 공통 틀 쓰는 법

회원 화면(S01~S07)과 관리자 화면(S08~S17)이 함께 쓰는 바탕입니다. 새 화면은 이 틀 위에 화면 파일과 API 함수만 더해 만듭니다.

## 화면에서 확인할 흐름

| 화면 | 경로 | 동작 |
|---|---|---|
| 물품 탐색 | `/items` → `/items/:id` | 검색·정렬·페이지는 주소에 둡니다. 분류를 바꾸면 검색어를 비웁니다. 목록에서 상세로 들어왔다면 목록 복귀 시 기존 조건을 되살립니다. |
| 내 대여 | `/rentals` → `/rentals/:id` | 현재 대여와 반납 완료를 구분합니다. 본인 반납 신청은 처리 전에만 취소할 수 있습니다. |
| 내 정보 | `/me` | 이름·프로필을 바꾸고 연체와 이용 정지를 확인합니다. [비밀번호 보유 여부](../api/MEMBER.md#회원-탈퇴)에 따라 탈퇴 확인 방법이 달라집니다. |
| 관리자 물품 | `/admin/items/new` · `/admin/items/:id` | 원문 언어를 정하고 사진 초안을 확인해 등록합니다. 원문 수정 후 재검토할 번역을 확인합니다. |
| 관리자 현황 | `/admin` · `/admin/returns` · `/admin/overdue` | 반납 확인과 실시간 연체 판정, 시점별 집계를 구분합니다. |

2026-12-22 [#101](https://github.com/khanna01/BILIM/pull/101)에서 일반 대여 확인과 수리 이력 표시를 다듬었습니다. 12/23 [#108](https://github.com/khanna01/BILIM/pull/108)에서 모바일 챗봇과 탐색 화면을, [#110](https://github.com/khanna01/BILIM/pull/110)에서 물품 번역을 반영했습니다. [#111](https://github.com/khanna01/BILIM/pull/111)에서 모달 구조와 레이아웃 이동을, [#112](https://github.com/khanna01/BILIM/pull/112)에서 목록 복귀·검색과 챗봇 문의·대기 표시, 탈퇴 안내를 손봤습니다.

## 실행

```sh
cd frontend
npm ci
npm run dev
```

- 개발 서버가 `/api` 요청을 백엔드로 넘깁니다. 기본 주소는 `http://localhost:8080`이고, 다르면 `.env.example`을 `.env.local`로 복사해 `API_PROXY_TARGET`을 고칩니다.
- 패키지는 npm만 씁니다.
- 배포할 때는 웹 서버가 세 가지를 해야 합니다. ① `/api`를 백엔드로 전달 ② 원래 Host 헤더 유지(바꾸면 백엔드가 CORS 요청으로 보고 403) ③ 없는 경로는 `index.html`로 응답(새로고침 대응)

## 폴더

| 폴더 | 내용 | 주로 고치는 사람 |
|---|---|---|
| `src/api/` | 서버 호출 함수. 화면은 axios를 직접 부르지 않습니다 | 기능 담당자가 자기 파일 |
| `src/stores/auth.js` | 로그인한 사람(`user`, `isAdmin`), `login()`, `logout()` | 공통 |
| `src/router/memberRoutes.js`, `adminRoutes.js` | 회원·관리자 경로 | 화면 담당자 |
| `src/layouts/` | 로그인, 회원, 관리자 배경과 메뉴 | 공통 |
| `src/components/common/` | 공용 부품 | 공통 |
| `src/views/member/`, `src/views/admin/` | 화면 | 화면 담당자 |
| `src/constants/status.js` | 상태 값의 이름표와 색 | 공통 |
| `src/locales/` | 화면 문구. 언어마다 파일 하나(`ko`·`en`·`ja`·`zh-CN`). 챗봇의 자주 묻는 질문은 `faq/`에 따로 | 화면 담당자 |
| `src/i18n/` | 화면 언어 선택과 저장 | 공통 |

## 화면 하나를 추가하는 순서

예: 관리자 회원 목록

1. `src/api/`에 호출 함수를 만듭니다.

   ```js
   // src/api/adminMembers.js
   import { http } from './http'
   import { toPage } from './page'

   export async function fetchAdminMembers(params) {
     const { data } = await http.get('/admin/members', { params })
     return toPage(data) // { items, page, size, total }
   }
   ```

2. `src/views/admin/`에 화면을 만듭니다.

   ```vue
   <script setup>
   import { computed, ref, watch } from 'vue'
   import { fetchAdminMembers } from '@/api/adminMembers'
   import AsyncState from '@/components/common/AsyncState.vue'
   import BasePagination from '@/components/common/BasePagination.vue'
   import BaseTable from '@/components/common/BaseTable.vue'
   import PageHeader from '@/components/common/PageHeader.vue'
   import StatusBadge from '@/components/common/StatusBadge.vue'
   import { useAsync } from '@/composables/useAsync'
   import { t } from '@/i18n'

   const page = ref(1)
   const { data, loading, error, run } = useAsync(fetchAdminMembers)
   const load = () => run({ page: page.value, size: 20 })
   watch(page, load, { immediate: true })

   // 언어를 바꾸면 다시 계산되도록 computed로 감싼다
   const columns = computed(() => [
     { key: 'name', label: t('adminMember.name') },
     { key: 'status', label: t('adminMember.status') },
   ])
   </script>

   <template>
     <div class="stack">
       <PageHeader :title="$t('page.adminMembers')" :description="$t('adminMember.description')" />
       <AsyncState :loading="loading" :error="error" :empty="data?.items.length === 0" @retry="load">
         <BaseTable :columns="columns" :rows="data?.items ?? []">
           <template #cell-status="{ row }"><StatusBadge kind="member" :value="row.status" /></template>
         </BaseTable>
       </AsyncState>
       <!-- 쪽을 넘길 때 버튼이 사라지지 않게 AsyncState 밖에 둔다 -->
       <BasePagination v-model:page="page" :size="data?.size ?? 20" :total="data?.total ?? 0" />
     </div>
   </template>
   ```

3. `src/router/adminRoutes.js`에서 그 경로의 `PlaceholderView`를 새 화면으로 바꿉니다.

   ```js
   component: () => import('@/views/admin/MemberListView.vue'),
   ```

   탭 제목(`meta.title`)에는 문구의 key를 적습니다(`'page.adminMembers'`).

배경과 메뉴는 레이아웃이 그리므로 화면에는 본문만 넣습니다.

## 화면 언어

화면 설정 메뉴에서 자동·한국어·중국어(간체)·일본어·영어를 고릅니다. 자동은 브라우저가 알려 주는 기기 언어를 따르고, 네 언어가 아니면 영어입니다. 고른 값은 이 브라우저의 `localStorage`(`bilim.language`)에 남습니다.

문구를 더하는 순서:

1. `src/locales/ko.js`의 알맞은 묶음에 문구를 넣습니다. 값이 들어갈 자리는 `{name}`처럼 씁니다.
2. 같은 key로 `en.js`, `ja.js`, `zh-CN.js`에도 넣습니다. 영어에서 개수에 따라 말이 달라지면 `'{n} day | {n} days'`처럼 단수와 복수를 적습니다.
3. 화면에서 부릅니다.

   | 쓰는 곳 | 방법 |
   |---|---|
   | `<template>` | `{{ $t('common.search') }}`, `:label="$t('auth.email')"` |
   | `<script>`, `.js` | `import { t } from '@/i18n'` 뒤 `t('auth.nameRequired')` |
   | 값 넣기 | `t('nav.userName', { name })` |
   | 개수 | `'{n} day \| {n} days'`로 적고 `t(key, 3)` |

4. `npm run check:i18n`으로 빠진 문구가 없는지 확인합니다.

알아 둘 것:

- `<script>`에서 표의 열이나 탭처럼 문구가 든 목록은 `computed`로 감쌉니다. 그냥 상수로 두면 언어를 바꿔도 처음 문구가 남습니다. 메뉴처럼 바뀌지 않는 목록은 상수에 key만 적고 `<template>`에서 `$t(menu.label)`로 불러도 됩니다.
- 회원 물품 목록·상세는 `locale`을 보내 [물품명과 설명 번역](../api/ITEM.md#물품명과-설명-번역-109)을 받습니다. 준비된 번역이 없으면 원문을 표시합니다. 분류는 한국어 값으로 저장하고 표시 문구만 바꿉니다. 메모는 자동 번역하지 않습니다.
- 서버 오류는 한국어 화면에서 서버의 `message`를, 다른 언어에서 `error.<code>` 문구를 보여 줍니다. 서버에 `ErrorCode`를 더하면 네 파일의 `error`에도 넣습니다. 빠뜨리면 다른 언어에서도 서버의 한국어 문구가 나옵니다. `INVALID_INPUT`은 칸마다 다른 서버 문구가 다른 언어에서는 일반 안내 하나로 나오므로, 칸별 검사는 화면에서 먼저 합니다.
- 이미 떠 있는 입력 오류와 완료 안내는 언어를 바꿔도 그대로이고, 다음에 누를 때 새 언어로 나옵니다.

## 공용 부품

| 부품 | 쓰임 |
|---|---|
| `BaseButton` | `variant`(primary·secondary·danger), `size="sm"`, `loading`, `to`(링크가 됨) |
| `BaseTable` | `columns`, `rows`. 칸 모양은 `#cell-열이름` 슬롯. 좁은 화면에서는 카드로 바뀜 |
| `BasePagination` | `v-model:page`(1부터), `size`, `total` |
| `BaseModal` | `v-model`, `title`, `busy`(처리 중 닫힘 방지), `#footer` 슬롯 |
| `StatusBadge` | `kind`(item·rental·returnRequest·member)와 `value`(서버 상태 값) |
| `AsyncState` | 로딩·오류·빈 결과·내용 중 하나만 표시. `useAsync`와 함께 사용 |
| `FormField` | 라벨·오류 문구와 입력칸 연결. 입력칸에 `v-bind="field"`와 `class="input"` |
| `SearchBar`, `FilterChips` | 검색줄, 하나만 고르는 버튼 줄 |
| `PageHeader`, `StatCard`, `NoticeBox`, `InfoList` | 제목, 숫자 카드, 안내 상자, 이름과 값 목록 |
| `DisplaySettings` | 화면 설정 메뉴(언어·테마). 레이아웃 세 개에 들어 있어 화면에서는 넣지 않음 |
| `chat/ChatBot` | 오른쪽 아래 [챗봇](../ai/CHATBOT.md). 회원 레이아웃에만 들어 있어 화면에서는 넣지 않음 |

`main.css`의 `.card`, `.stack`(세로 간격), `.actions`(오른쪽 버튼 줄), `.grid-3`도 그대로 쓸 수 있습니다. 색은 같은 파일 위쪽 변수를 씁니다.

## 테마와 색

화면 설정 메뉴에서 자동(기기 설정), 라이트, 다크를 고릅니다. 처음에는 자동입니다.

- 색은 `main.css` 위쪽에 `--color-이름: light-dark(라이트, 다크)`로 한 쌍씩 적혀 있습니다. 화면에서는 `var(--color-이름)`만 쓰면 두 테마에 모두 맞습니다.
- `#fff`처럼 색을 직접 적으면 다크 화면에서 그 부분만 밝게 남습니다. 맞는 변수가 없으면 `main.css`에 한 쌍을 더합니다. 물품 기본 그림(`ItemIllustration`)의 색만 예외로 그 파일에 있습니다.
- `--color-primary`나 `--color-navy`를 배경으로 쓰면 글자는 `--color-on-accent`로 씁니다. 다크에서는 배경이 밝아져 흰 글자가 보이지 않습니다.
- 고른 값은 `localStorage`의 `bilim.theme`에 저장합니다. `index.html`의 스크립트가 화면을 그리기 전에 읽어 `<html data-theme>`에 적습니다.

## 회원 대여 API

개발·배포 화면 모두 `src/api/rentals.js`에서 실제 API를 호출합니다. 테스트할 때는 로컬 개발 DB에 연결된 서버를 사용하세요.

| 함수 | API (/api/v1 기준) | 동작 |
|---|---|---|
| `createRental` | `POST /rentals` | 응답의 rentalId로 대여 상세 이동 |
| `fetchMyRentals` | `GET /rentals` | progress, page, size, locale로 목록 조회. translatedName이 없으면 대여 당시 itemName 표시 |
| `fetchMyRentalSummary` | `GET /rentals/summary` | 미반납·신청 대기·현재 연체 건수 조회 |
| `fetchRental` | `GET /rentals/{id}` | 서버의 대여 상태와 반납 이력 표시. 번역은 물품 상세에서 따로 조회 |
| `requestReturn` | `POST /rentals/{id}/return-requests` | 신청 후 현재 상세 또는 목록과 건수 다시 조회 |
| `cancelReturn` | `PATCH /rentals/{id}/return-requests/{requestId}/cancel` | 본인의 대기 신청 번호를 대조해 취소 |

반납 신청 후에는 관리자 확인 전까지 미반납 상태로 남습니다. 대기 중인 신청은 취소할 수 있습니다. 재신청하면 새 번호를 받습니다. 분실로 자동 반려된 경우에는 물품 상태가 대여 중으로 복원된 뒤 다시 신청합니다.

## 지킬 것

- **시각:** 서버는 오프셋 없는 UTC를 줍니다. `new Date(값)`을 직접 쓰면 9시간 어긋나므로 `utils/datetime.js`의 `formatDateTime`, `formatDate`를 씁니다.
- **오류:** 저장·신청 버튼에서는 `toApiError(error)`로 바꿔 `message`를 보여 주고, 분기는 `code`로 합니다(C18).
- **화면 파일을 못 받을 때:** 새로 배포돼 옛 파일이 없어졌거나 연결이 끊기면 화면 이동이 실패합니다. `router/index.js`의 `onError`가 「서버에 연결할 수 없습니다」 화면으로 보내고 서버에 닿으면 페이지를 다시 열므로, 화면마다 따로 처리하지 않습니다.
- **권한:** 경로의 `meta.role`은 화면 안내용입니다. 실제 권한은 서버가 검사합니다.

## 로그인과 토큰 갱신

1. 로그인하면 토큰 두 개를 `localStorage`에 저장하고 내 정보를 조회해 역할에 맞는 첫 화면으로 보냅니다.
2. `http`로 보내는 요청에는 Access Token이 자동으로 붙습니다.
3. 서버가 `EXPIRED_ACCESS_TOKEN`을 주면 갱신한 뒤 원래 요청을 한 번 다시 보냅니다. 동시에 여러 요청이 만료돼도 갱신은 한 번만 합니다.
4. 갱신할 수 없으면 토큰을 지우고 로그인 화면으로 보냅니다. 서버 오류(500)나 연결 실패로는 로그인을 풀지 않습니다.

로그인·회원가입·갱신은 Authorization 헤더가 붙으면 안 되므로 `publicHttp`를 씁니다.
