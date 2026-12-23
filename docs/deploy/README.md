# 배포

Docker Compose로 화면·API·DB를 한 번에 띄운다. 로컬과 홈서버가 같은 `compose.yaml`을 쓴다.

- 관련: NFR-06, 이슈 #26
- 외부 공개는 Cloudflare Tunnel로 하고, 여는 기간은 담당자가 정한다.

## 시스템 구성

```mermaid
flowchart LR
  user[브라우저]
  subgraph host[서버 한 대 · Docker Compose]
    tunnel["tunnel<br/>cloudflared · 평소 꺼짐"]
    web["web<br/>nginx + Vue 빌드 결과"]
    backend["backend<br/>Spring Boot · Java 21"]
    db[("db<br/>MySQL 8.4")]
    v1[/"볼륨 db-data"/]
    v2[/"볼륨 uploads"/]
  end
  user -->|"공개할 때만 HTTPS"| cf[Cloudflare]
  cf -->|"서버가 먼저 걸어 둔 연결"| tunnel
  tunnel --> web
  user -->|"서버 안에서만 127.0.0.1:5185"| web
  web -->|"/api/ 만 전달"| backend
  backend -->|"내부 네트워크 data"| db
  db --- v1
  backend --- v2
  backend --> ext["선택 연동<br/>AI · Google · Resend"]
```

| 서비스 | 하는 일 | 밖에서 접근 | 메모리 상한 |
|---|---|---|---|
| web | Vue 화면을 내보내고 `/api/` 요청을 backend로 넘긴다 | 그 컴퓨터의 `127.0.0.1:5185`만 | 128MB |
| backend | API | 안 됨 | 768MB |
| db | MySQL. 인터넷과 끊긴 내부 네트워크에만 연결 | 안 됨 | 768MB |
| tunnel | 외부 공개용. 켤 때만 뜬다 | Cloudflare를 거쳐 web으로만 | 128MB |

- 화면과 API의 주소가 같아서 브라우저의 CORS 제한에 걸리지 않는다.
- Swagger는 넘기지 않으므로 이 구성에서는 열리지 않는다. 개발할 때 백엔드를 직접 실행해서 본다.
- `compose.yaml`의 `127.0.0.1`을 지우지 않는다. 도커가 여는 포트는 서버 방화벽(ufw)을 거치지 않아 바로 외부에 열린다.

## 선택 기능과 외부 연동

```mermaid
flowchart LR
  api["Spring Boot"]
  api -->|"사진 초안 · 챗봇 · 번역"| primary["기본 AI<br/>GMS 설정 또는 Claude 등"]
  api -->|"챗봇·번역 기본 호출 실패"| backup["Gemini<br/>예비 키가 있을 때"]
  api -->|"ID 토큰 검증용 공개 키"| google[Google]
  api -->|"비밀번호 재설정 메일"| resend[Resend]
```

[Compose](../../compose.yaml)에서 backend에 실제로 전달하는 값과 [서버 기본값](../../backend/src/main/resources/application.properties)을 구분한다. `.env`는 저장소에 넣지 않는다.

| 기능 | 설정 | 동작 |
|---|---|---|
| 본인 인증 | `GOOGLE_CLIENT_ID` | 생략하면 Google 버튼을 숨긴다. [로그인·탈퇴](../api/AUTH.md#6-구글-로그인)용 앱 ID다. |
| 재설정 메일 | `RESEND_API_KEY`, `MAIL_FROM`, `PUBLIC_ORIGIN` | Compose는 공개 주소를 `WEB_BASE_URL`로 넘긴다. 키나 주소가 없으면 메일 요청에 503을 반환한다. |
| 기본 AI | `GMS_API_KEY`, 선택 `GMS_MODEL`·`GMS_BASE_URL` | 코드 기본값은 SSAFY GMS와 `gpt-5.4-nano`다. [기존 시험에서 사용한 Claude 설정](../ai/ITEM_DRAFT.md#설정)은 별도다. |
| 예비 AI | `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_REASONING_EFFORT` | 키가 있을 때만 챗봇·번역의 기본 호출 오류, 시간 초과, 빈 답에 한해 한 번 더 요청한다. 기본 모델명은 `gemini-helium`, 추론 설정은 `low`다. |
| 정기 집계 | `RENTAL_ATTENTION_ENABLED` | 기본값 false. 켜면 기본적으로 매일 한국 시간 09시에 연체와 24시간 안의 반납 임박을 집계한다. |

- 기본 AI 키가 없어서 발생한 호출 예외도 예비 키가 있으면 전환 대상이다. 비어 있지 않은 답을 받은 뒤 JSON 형식이나 추천 대상 검증에 실패한 경우에는 다시 호출하지 않는다. 사진 초안은 예비 호출을 허용하지 않는다.
- 번역은 원문 이외의 세 언어를 한 건씩 처리한다. [작업자](../../backend/src/main/java/com/ssafy/bilim/item/service/TranslationWorker.java)는 기본 활성이다. 시작 3초 뒤 첫 작업을 확인하고 실행 종료 후 다시 3초를 기다린다. 호출 실패는 FAILED로 남기며 다음 주기에 자동 재시도하지 않는다. API 키가 없더라도 앱은 기동한다.
- 작업자는 백엔드 프로세스에 `BILIM_TRANSLATIONS_ENABLED=false`를 전달하면 중지된다. 현재 Compose는 이 항목을 전달하지 않으므로 루트 `.env`에만 적어서는 적용되지 않는다. 이 설정은 자동 작업자에만 적용되며 수동 재생성 요청은 별도다.
- [기존 DB에 번역 추가](../database/README.md#빈-db와-기존-db)는 원문 언어를 확인한 뒤 진행한다. 기존 물품의 일괄 예약 전에는 대상 ID와 예상 호출량을 확인한다.

## 처음 띄우기

1. 레포 루트에서 환경 파일을 만들고 빈 값 세 개를 채운다. 만드는 명령은 파일 안에 있다. `backend/.env.example`의 예시 키는 공개된 값이므로 쓰지 않는다.

   ```bash
   cp .env.example .env && chmod 600 .env
   ```

2. 빌드하고 띄운다. 세 서비스가 모두 준비될 때까지 기다린다.

   ```bash
   docker compose up -d --build --wait
   ```

3. <http://localhost:5185>를 열어 로그인 화면을 확인한다. 제출용 예제를 넣을 때는 [로컬 실행 안내](../../README.md#로컬에서-실행하기)의 프로젝트 이름과 명령을 처음부터 일관되게 쓴다. 예제 적재는 가입 전에 한다.

`docs/database/schema.sql`과 `docs/database/spring-batch-mysql.sql`은 DB 볼륨이 비어 있는 첫 실행에만 이 순서로 적용된다.

### 관리자 계정 만들기

**빈 로컬 시험 환경에서만** 직접 가입한 관리자용 계정 하나의 역할을 바꾼다. 기본 Compose 프로젝트는 `bilim`이다. 루트 README의 예제는 `bilim-demo`를 쓰므로 아래 블록도 그 이름을 사용한다. 다른 이름으로 시작했다면 같은 이름으로 맞춘다. 이메일은 가입에 사용한 소문자 주소로 바꾼다.

```sh
docker compose -p bilim-demo exec db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" "$MYSQL_DATABASE"'
```

```sql
SELECT id, email, role, status FROM members WHERE email='admin@example.com';
```

본인이 만든 ACTIVE 회원 한 명인지 확인한다. 아래 `123`은 앞에서 확인한 실제 ID로 바꾼다.

```sql
UPDATE members SET role='ADMIN'
WHERE id=123 AND email='admin@example.com' AND role='MEMBER' AND status='ACTIVE';
SELECT id, email, role FROM members WHERE id=123;
```

한 행 변경과 ADMIN 표시를 확인하고 `exit`로 종료한다. 관리자와 회원은 별도 계정을 사용한다.

## 자동 배포

main에 병합하면 홈서버가 스스로 새 버전으로 바뀐다. 병합부터 보통 10분 안쪽이다.

```mermaid
flowchart LR
  merge[main에 병합] --> ci["GitHub Actions<br/>테스트 · 이미지 빌드"]
  ci -->|"모두 성공"| ghcr[("GHCR<br/>커밋 번호로 저장")]
  server["홈서버 cron<br/>3분마다 확인"] -->|"성공한 최신 커밋을 받아 감"| ghcr
  server --> check{"정상으로 뜨나"}
  check -->|예| done[새 버전 사용]
  check -->|아니요| back[이전 버전으로 복구]
```

- 검사와 이미지 게시는 `.github/workflows/ci.yml`, 서버에서 바꾸는 일은 `deploy/autodeploy.sh`가 한다.
- 서버가 먼저 확인하러 나가므로 서버로 들어오는 접속을 열지 않고, 레포에도 서버 비밀번호나 키가 없다.
- backend와 web만 바꾼다. 바뀌는 동안 20~40초쯤 화면이 열리지 않을 수 있다.
- DB, 사진, 터널은 건드리지 않고 `.env`에서는 `IMAGE_TAG`만 고친다.
- **발표나 시연 전에는 꺼 둔다.** 누군가 병합하면 시연 중에도 바뀐다.

| 할 일 | 서버의 `~/bilim`에서 |
|---|---|
| 기록 보기 | `tail -n 20 autodeploy/log` |
| 끄기 | `touch autodeploy/off` |
| 켜기 | `rm autodeploy/off` |
| 실패한 커밋 다시 시도 | `rm autodeploy/failed` |

**되돌리기:** 먼저 끄고(켜 두면 3분 안에 최신 버전으로 돌아간다), `.env`의 `IMAGE_TAG`를 이전 커밋 번호로 바꾼 뒤 아래를 실행한다.

```bash
docker compose up -d --no-build --wait
```

고친 커밋이 병합되면, 문제가 있던 커밋 번호를 적어 두고 켠다. 적지 않으면 고친 커밋의 테스트가 끝나기 전에 문제 버전이 다시 올라갈 수 있다.

```bash
echo 문제커밋7자리 >> autodeploy/failed && rm autodeploy/off
```

손으로 배포할 때(「홈서버에 올리기」)도 먼저 끈다.

### 자동 배포가 멈췄을 때

기록에 `멈춤`이 있으면 사람이 할 일이 있다는 뜻이다. 서버의 파일이 main과 같아지면 다음 확인 때 스스로 배포한다.

- **`schema.sql`이 바뀜:** 이미 데이터가 있는 DB에는 적용되지 않는다. 「스키마가 바뀌었을 때」대로 백업하고 바뀐 SQL을 직접 실행한 다음, 새 `schema.sql`을 서버에 복사한다. **SQL을 실행하기 전에 파일부터 복사하면 DB가 옛 구조인 채로 배포된다.**
- **`spring-batch-mysql.sql`이 바뀜:** 순서는 `schema.sql`과 같다. 이 파일을 통째로 다시 실행하지 않고, Spring Batch의 공식 마이그레이션에서 바뀐 SQL을 찾아 실행한다. `BATCH_*` 테이블이 아직 없는 DB라면 [처음 설치](../test/RENTAL_ATTENTION.md#서버-적용-체크리스트)를 먼저 한다.
- **`compose.yaml`이 바뀜:** 새 환경 변수가 있으면 서버 `.env`에 먼저 넣고, 새 `compose.yaml`을 복사한다. `volumes`에 레포의 파일이 새로 연결됐으면 그 파일을 `compose.yaml`보다 먼저 복사한다. 파일이 없으면 도커가 같은 이름의 빈 폴더를 만든다. db나 tunnel, 네트워크가 바뀌었으면 자동으로 반영되지 않으므로 서버에서 `docker compose up -d --no-build --wait`도 직접 실행한다.

파일은 main을 받은 컴퓨터의 레포 루트에서 보낸다. 바뀐 파일만 적는다.

```bash
rsync -R docs/database/schema.sql my-server:bilim/
```

`배포 실패`는 새 버전이 정상으로 뜨지 않아 이전 버전으로 돌아간 것이다. 바로 위에 컨테이너 로그가 있다. 같은 커밋은 다시 시도하지 않고 다음 커밋을 기다린다.

### 처음 한 번 설치

「홈서버에 올리기」로 서버가 이미 떠 있고, 이 기능이 병합된 뒤 main의 CI가 한 번 성공한 다음에 한다.

1. 스크립트를 보낸다. 스크립트는 자동으로 갱신되지 않으므로 고치면 다시 보낸다.

   ```bash
   scp deploy/autodeploy.sh my-server:bilim/
   ```

2. 서버에서 한 번 직접 실행하고 기록을 본다.

   ```bash
   ssh my-server 'cd ~/bilim && ./autodeploy.sh; tail -n 20 autodeploy/log'
   ```

   `이미지를 받지 못함`이면 GHCR의 패키지가 비공개인 것이다. 둘 중 하나를 한다.
   - 레포 주인이 GitHub 프로필의 **Packages**에서 `bilim-backend`와 `bilim-web`을 각각 열고 **Package settings → Change visibility → Public**을 누른다. 코드가 이미 공개라 새로 드러나는 것은 없다. 공개한 패키지는 다시 비공개로 바꿀 수 없다.
   - 또는 레포에 권한이 있는 사람이 `read:packages`만 있는 토큰을 만들어 서버에서 `docker login ghcr.io`를 한다.

3. 3분마다 실행되게 등록한다.

   ```bash
   ssh my-server '(crontab -l 2>/dev/null; echo "*/3 * * * * \$HOME/bilim/autodeploy.sh >> \$HOME/bilim/autodeploy/cron.log 2>&1") | crontab - && crontab -l'
   ```

## 홈서버에 올리기

평소에는 「자동 배포」가 한다. 아래는 처음 설치하거나 손으로 올릴 때의 순서다.

이미지는 개발용 컴퓨터에서 만들어 보낸다. 서버의 메모리를 빌드에 쓰지 않고 서버에 소스도 두지 않는다. 아래 `my-server`는 예시다. 실제 서버의 SSH 접속 이름으로 바꿔 쓴다.

1. main의 최신 코드로 서버용(amd64) 이미지를 만든다. 태그는 커밋 번호로 붙인다. 레포 루트에 「처음 띄우기」에서 만든 `.env`가 있어야 한다.

   ```bash
   git switch main && git pull && git status --short
   ```

   ```bash
   TAG=$(git rev-parse --short HEAD); IMAGE_TAG=$TAG DOCKER_DEFAULT_PLATFORM=linux/amd64 docker compose build
   ```

2. 같은 터미널에서 이미지와 설정 파일을 보낸다.

   ```bash
   docker save bilim-backend:$TAG bilim-web:$TAG | gzip | ssh my-server 'gunzip | docker load'
   ```

   ```bash
   ssh my-server 'mkdir -p ~/bilim' && rsync -R compose.yaml .env.example docs/database/schema.sql docs/database/spring-batch-mysql.sql my-server:bilim/
   ```

3. 처음 한 번만, 서버에서 환경 파일을 만들고 빈 값을 새로 생성해 채운다. 로컬의 `.env`를 복사하지 않는다.

   ```bash
   ssh -t my-server 'cd ~/bilim && cp -n .env.example .env && chmod 600 .env && nano .env'
   ```

4. 서버의 `~/bilim/.env`에서 `IMAGE_TAG`를 1번의 커밋 번호로 바꾸고 띄운다.

   ```bash
   ssh my-server 'cd ~/bilim && docker compose up -d --no-build --wait && docker compose ps'
   ```

5. 개발용 컴퓨터에서 터널을 열고 <http://localhost:8185>로 확인한다.

   ```bash
   ssh -N -L 8185:127.0.0.1:5185 my-server
   ```

**되돌리기:** 서버 `.env`의 `IMAGE_TAG`를 이전 커밋 번호로 바꾸고 4번을 다시 실행한다.

서버나 인터넷을 쓸 수 없을 때는 노트북에서 「처음 띄우기」를 그대로 실행해 시연한다.

### 외부에 공개할 때 (Cloudflare Tunnel)

도메인이 Cloudflare에 있어야 한다. 아래 `bilim.example.com`은 실제 주소로 바꾼다.

**열기 전 점검**

- [ ] 기능 PR이 모두 병합됐고, 그 버전으로 홈서버에 다시 배포했다.
- [ ] 대여 화면이 [#99에서 연결한 실 API](../frontend/README.md#회원-대여-api)로 동작하는지 확인했다.
- [ ] 로그인 시도 횟수 제한이 없다. 여는 기간을 짧게 정하거나 Cloudflare Access로 들어올 사람을 제한했다.
- [ ] Cloudflare 계정에 2단계 인증을 켰다. 이 계정에 들어오면 터널의 연결 대상을 바꿔 집 안의 다른 기기까지 밖에 내놓을 수 있다.
- [ ] 배포 담당자가 여는 것을 승인했다.

**여는 순서**

1. Cloudflare 대시보드의 **Networking → Tunnels**에서 터널을 만들고 토큰을 복사한다.
2. 그 터널의 **Routes → Add route → Published application**에서 주소를 정하고 **Service URL**에 `http://web:80`을 넣는다. `web`은 `compose.yaml`의 서비스 이름이다. **다른 주소는 넣지 않는다.**
3. 「홈서버에 올리기」 2번의 `rsync`로 최신 `compose.yaml`을 보낸다. 서버의 `~/bilim/.env`에 `TUNNEL_TOKEN`과 `PUBLIC_ORIGIN=https://bilim.example.com`을 넣는다(줄이 없으면 추가한다). 토큰은 이 서버 한 곳에만 두고 채팅·이슈·커밋에 적지 않는다. `docker inspect`와 `docker compose config`의 출력에도 토큰과 DB 비밀번호가 그대로 보이니 붙여 넣지 않는다.
4. 바뀐 설정을 반영하고 터널을 켠다. 터널은 이렇게 이름을 적을 때만 켜진다.

   ```bash
   ssh my-server 'cd ~/bilim && docker compose up -d --no-build --wait && docker compose up -d --no-build tunnel'
   ```

   토큰이 틀려도 위 명령은 성공으로 끝난다. 로그에 `Registered tunnel connection`이 나오는지 본다.

   ```bash
   ssh my-server 'cd ~/bilim && docker compose logs --tail 20 tunnel'
   ```

5. 휴대폰 데이터처럼 다른 인터넷에서 주소를 열어 로그인까지 확인한다.

닫을 때는 터널을 끄고, 상태가 `exited`인지 확인한다. 켜 둔 채로 두면 서버를 다시 켠 뒤에도 공개된다.

```bash
ssh my-server 'cd ~/bilim && docker compose stop tunnel && docker compose ps -a tunnel'
```

다시 쓸 일이 없으면 Cloudflare 대시보드에서 터널도 지운다. 그래야 토큰이 무효가 된다.

- 여는 동안에는 누구나 가입할 수 있다. 필요한 기간에만 연다.
- 화면은 열리는데 로그인이 403이면 `PUBLIC_ORIGIN`이 실제 주소와 같은지 본다(`https://` 포함, 끝에 `/` 없음).

## 운영

| 할 일 | 명령 |
|---|---|
| 상태 | `docker compose ps` |
| 로그 | `docker compose logs -f backend` |
| 메모리 | `docker stats --no-stream` |
| 멈추기(데이터 유지) | `docker compose --profile tunnel down` |

**`docker compose --profile tunnel down -v`는 DB와 사진을 모두 지운다.** `--profile tunnel`을 빼면 켜 둔 터널이 남아, 다시 띄우는 순간 빈 DB가 공개된다.

### 백업

DB와 사진은 함께 백업한다.

```bash
docker compose exec -T db sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysqldump -uroot --single-transaction bilim' > bilim-$(date +%y%m%d).sql
```

```bash
docker compose exec -T backend tar -C /app/uploads -cf - . > uploads-$(date +%y%m%d).tar
```

되살릴 때는 파일 이름을 바꿔 아래 순서대로 실행한다. 지금 있는 DB 내용은 백업 시점으로 바뀐다. 복구 중의 요청이 섞이지 않게 backend를 먼저 멈춘다.

```bash
docker compose stop backend
```

```bash
docker compose exec -T db sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot bilim' < bilim-날짜.sql
```

```bash
docker compose start backend
```

```bash
docker compose exec -T backend tar -C /app/uploads -xf - < uploads-날짜.tar
```

사진 복구는 백업 뒤에 올라온 파일을 지우지 않는다. DB에 없는 사진 파일이 남을 수 있다.

### 스키마가 바뀌었을 때

이미 데이터가 있는 DB에는 `schema.sql`과 `spring-batch-mysql.sql`이 다시 적용되지 않는다. 먼저 백업하고 바뀐 부분의 SQL을 직접 실행한다. 지워도 되는 시연 데이터뿐이라면 `docker compose --profile tunnel down -v` 뒤 다시 띄운다.

첫 실행이 스키마 적용 중에 실패했을 때도 볼륨이 반쯤 만들어진 채 남으므로 같은 방법으로 처음부터 다시 만든다.

### 연체·반납 임박 집계 켜고 끄기

처음에는 꺼져 있다. DB에 `BATCH_*` 테이블 9개가 있는지 먼저 확인한다([확인과 설치](../test/RENTAL_ATTENTION.md#서버-적용-체크리스트)). `.env`에서 `RENTAL_ATTENTION_ENABLED`를 `true`나 `false`로 바꾸고(줄이 없으면 추가) backend만 다시 만든다. 20~40초쯤 화면이 열리지 않을 수 있다.

```bash
docker compose up -d --no-build --no-deps --wait backend
```

```bash
docker compose exec backend printenv | grep RENTAL_ATTENTION
```

- 집계는 매일 한국 시간 09:00에 돈다. 그 시각에 서버가 꺼져 있었으면 그날 집계는 건너뛴다.
- 실행 시각을 바꿀 때 `.env`의 cron 값에는 따옴표가 없어도 된다. 예: `RENTAL_ATTENTION_CRON=0 30 8 * * *`

### 환경변수나 파일 저장을 추가할 때

- 사진은 `UPLOAD_DIR`(`/app/uploads`)에 저장해야 재배포 뒤에도 남는다.
- 사진을 내려 주는 주소는 `/api/` 아래에 둔다. 다른 주소는 nginx가 화면(index.html)으로 응답한다.
- 환경변수는 `.env`에 적는 것만으로는 컨테이너에 전달되지 않는다. `compose.yaml`의 `backend.environment`와 `.env.example`에도 추가한다.
