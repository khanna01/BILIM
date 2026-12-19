# 프런트 공통 틀 쓰는 법

회원 화면(S01~S07)과 관리자 화면(S08~S17)이 함께 쓰는 바탕입니다. 새 화면은 이 틀 위에 화면 파일과 API 함수만 더해 만듭니다.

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
| `src/constants/status.js` | 상태 값의 한글 문구와 색 | 공통 |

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
   import { ref, watch } from 'vue'
   import { fetchAdminMembers } from '@/api/adminMembers'
   import AsyncState from '@/components/common/AsyncState.vue'
   import BasePagination from '@/components/common/BasePagination.vue'
   import BaseTable from '@/components/common/BaseTable.vue'
   import PageHeader from '@/components/common/PageHeader.vue'
   import StatusBadge from '@/components/common/StatusBadge.vue'
   import { useAsync } from '@/composables/useAsync'

   const page = ref(1)
   const { data, loading, error, run } = useAsync(fetchAdminMembers)
   const load = () => run({ page: page.value, size: 20 })
   watch(page, load, { immediate: true })

   const columns = [
     { key: 'name', label: '회원' },
     { key: 'status', label: '상태' },
   ]
   </script>

   <template>
     <div class="stack">
       <PageHeader title="회원 관리" description="회원별 이용 현황과 상태를 확인합니다." />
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

배경과 메뉴는 레이아웃이 그리므로 화면에는 본문만 넣습니다.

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
| `DisplaySettings` | 화면 설정 메뉴(테마). 레이아웃 세 개에 들어 있어 화면에서는 넣지 않음 |

`main.css`의 `.card`, `.stack`(세로 간격), `.actions`(오른쪽 버튼 줄), `.grid-3`도 그대로 쓸 수 있습니다. 색은 같은 파일 위쪽 변수를 씁니다.

## 테마와 색

화면 설정 메뉴에서 자동(기기 설정), 라이트, 다크를 고릅니다. 처음에는 자동입니다.

- 색은 `main.css` 위쪽에 `--color-이름: light-dark(라이트, 다크)`로 한 쌍씩 적혀 있습니다. 화면에서는 `var(--color-이름)`만 쓰면 두 테마에 모두 맞습니다.
- `#fff`처럼 색을 직접 적으면 다크 화면에서 그 부분만 밝게 남습니다. 맞는 변수가 없으면 `main.css`에 한 쌍을 더합니다. 물품 기본 그림(`ItemIllustration`)의 색만 예외로 그 파일에 있습니다.
- `--color-primary`나 `--color-navy`를 배경으로 쓰면 글자는 `--color-on-accent`로 씁니다. 다크에서는 배경이 밝아져 흰 글자가 보이지 않습니다.
- 고른 값은 `localStorage`의 `bilim.theme`에 저장합니다. `index.html`의 스크립트가 화면을 그리기 전에 읽어 `<html data-theme>`에 적습니다.

## 대여 API 연결하기

대여·내 대여·대여 상세·반납 신청 화면은 **예시 데이터**로 움직입니다. 화면 위에 「예시 데이터」 안내가 보이는 동안은 서버에 아무것도 저장되지 않습니다. 배포한 화면(`npm run build`)에서는 「준비 중」 안내가 나오고 대여와 반납 신청 버튼이 눌리지 않습니다. 기록 없이 물품을 가져가는 일을 막기 위해서입니다.

1. `src/api/rentals.js`에서 함수마다 `return example…` 줄을 바로 위 「연결」 주석의 코드로 바꿉니다. **다섯 함수를 한 PR에서 함께 바꿉니다.** 일부만 바꾸면 실제로 대여했는데 내 대여에는 예시 목록이 나옵니다.
2. 같은 파일의 `USES_EXAMPLE_RENTALS`를 `false`로 하고 `src/examples/`를 지웁니다. 안내가 사라지고 배포한 화면에서도 버튼이 풀립니다.

| 함수 | API | 상태 |
|---|---|---|
| `createRental` | `POST /rentals` | 있음 |
| `fetchRental` | `GET /rentals/{id}` | 있음 |
| `requestReturn` | `POST /rentals/{id}/return-requests` | 있음 |
| `fetchMyRentals` | 내 대여 목록 | 아직 없음(4.4). 필드 이름은 관리자 대여 목록과 같게 둠 |
| `fetchMyRentalSummary` | 내 대여 건수 | 아직 없음(4.4) |

없는 API의 경로와 이름은 제안입니다. 응답 모양이 달라지면 화면 대신 `rentals.js`의 함수에서 맞춰 돌려주면 됩니다.

## 지킬 것

- **시각:** 서버는 오프셋 없는 UTC를 줍니다. `new Date(값)`을 직접 쓰면 9시간 어긋나므로 `utils/datetime.js`의 `formatDateTime`, `formatDate`를 씁니다.
- **오류:** 저장·신청 버튼에서는 `toApiError(error)`로 바꿔 `message`를 보여 주고, 분기는 `code`로 합니다(C18).
- **권한:** 경로의 `meta.role`은 화면 안내용입니다. 실제 권한은 서버가 검사합니다.

## 로그인과 토큰 갱신

1. 로그인하면 토큰 두 개를 `localStorage`에 저장하고 내 정보를 조회해 역할에 맞는 첫 화면으로 보냅니다.
2. `http`로 보내는 요청에는 Access Token이 자동으로 붙습니다.
3. 서버가 `EXPIRED_ACCESS_TOKEN`을 주면 갱신한 뒤 원래 요청을 한 번 다시 보냅니다. 동시에 여러 요청이 만료돼도 갱신은 한 번만 합니다.
4. 갱신할 수 없으면 토큰을 지우고 로그인 화면으로 보냅니다. 서버 오류(500)나 연결 실패로는 로그인을 풀지 않습니다.

로그인·회원가입·갱신은 Authorization 헤더가 붙으면 안 되므로 `publicHttp`를 씁니다.
