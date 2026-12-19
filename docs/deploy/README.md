# 배포

Docker Compose로 화면·API·DB를 한 번에 띄운다. 로컬과 홈서버가 같은 `compose.yaml`을 쓴다.

- 관련: NFR-06, 이슈 #26
- 홈서버에 올리는 시점과 외부 공개 방식은 담당자가 따로 정한다.

## 시스템 구성

```mermaid
flowchart LR
  user[브라우저]
  subgraph host[서버 한 대 · Docker Compose]
    web["web<br/>nginx + Vue 빌드 결과"]
    backend["backend<br/>Spring Boot · Java 21"]
    db[("db<br/>MySQL 8.4")]
    v1[/"볼륨 db-data"/]
    v2[/"볼륨 uploads"/]
  end
  user -->|"127.0.0.1:5185 또는 HTTPS 터널"| web
  web -->|"/api/ 만 전달"| backend
  backend -->|"내부 네트워크 data"| db
  db --- v1
  backend --- v2
```

| 서비스 | 하는 일 | 밖에서 접근 | 메모리 상한 |
|---|---|---|---|
| web | Vue 화면을 내보내고 `/api/` 요청을 backend로 넘긴다 | 그 컴퓨터의 `127.0.0.1:5185`만 | 128MB |
| backend | API | 안 됨 | 768MB |
| db | MySQL. 인터넷과 끊긴 내부 네트워크에만 연결 | 안 됨 | 768MB |

- 화면과 API의 주소가 같아서 브라우저의 CORS 제한에 걸리지 않는다.
- Swagger는 넘기지 않으므로 이 구성에서는 열리지 않는다. 개발할 때 백엔드를 직접 실행해서 본다.
- `compose.yaml`의 `127.0.0.1`을 지우지 않는다. 도커가 여는 포트는 서버 방화벽(ufw)을 거치지 않아 바로 외부에 열린다.

## 처음 띄우기

1. 레포 루트에서 환경 파일을 만들고 빈 값 세 개를 채운다. 만드는 명령은 파일 안에 있다. `backend/.env.example`의 예시 키는 공개된 값이므로 쓰지 않는다.

   ```bash
   cp .env.example .env && chmod 600 .env
   ```

2. 빌드하고 띄운다. 세 서비스가 모두 준비될 때까지 기다린다.

   ```bash
   docker compose up -d --build --wait
   ```

3. <http://localhost:5185>를 연다. 화면 작업(#24)이 들어오기 전에는 Vue 기본 화면이 나온다.

`docs/database/schema.sql`은 DB 볼륨이 비어 있는 첫 실행에만 적용된다.

### 관리자 계정 만들기

회원가입으로 만든 계정의 역할을 DB에서 바꾼다. 이메일은 소문자로 저장되어 있다.

```bash
docker compose exec db sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -ubilim bilim -e "UPDATE members SET role=\"ADMIN\" WHERE email=\"admin@example.com\""'
```

## 홈서버에 올리기

이미지는 개발용 컴퓨터에서 만들어 보낸다. 서버의 메모리를 빌드에 쓰지 않고 서버에 소스도 두지 않는다. 아래 `deskmini`는 SSH 접속 이름이다.

1. main의 최신 코드로 서버용(amd64) 이미지를 만든다. 태그는 커밋 번호로 붙인다. 레포 루트에 「처음 띄우기」에서 만든 `.env`가 있어야 한다.

   ```bash
   git switch main && git pull && git status --short
   ```

   ```bash
   TAG=$(git rev-parse --short HEAD); IMAGE_TAG=$TAG DOCKER_DEFAULT_PLATFORM=linux/amd64 docker compose build
   ```

2. 같은 터미널에서 이미지와 설정 파일을 보낸다.

   ```bash
   docker save bilim-backend:$TAG bilim-web:$TAG | gzip | ssh deskmini 'gunzip | docker load'
   ```

   ```bash
   ssh deskmini 'mkdir -p ~/bilim' && rsync -R compose.yaml .env.example docs/database/schema.sql deskmini:bilim/
   ```

3. 처음 한 번만, 서버에서 환경 파일을 만들고 빈 값을 새로 생성해 채운다. 로컬의 `.env`를 복사하지 않는다.

   ```bash
   ssh -t deskmini 'cd ~/bilim && cp -n .env.example .env && chmod 600 .env && nano .env'
   ```

4. 서버의 `~/bilim/.env`에서 `IMAGE_TAG`를 1번의 커밋 번호로 바꾸고 띄운다.

   ```bash
   ssh deskmini 'cd ~/bilim && docker compose up -d --no-build --wait && docker compose ps'
   ```

5. 개발용 컴퓨터에서 터널을 열고 <http://localhost:8185>로 확인한다.

   ```bash
   ssh -N -L 8185:127.0.0.1:5185 deskmini
   ```

**되돌리기:** 서버 `.env`의 `IMAGE_TAG`를 이전 커밋 번호로 바꾸고 4번을 다시 실행한다.

서버나 인터넷을 쓸 수 없을 때는 노트북에서 「처음 띄우기」를 그대로 실행해 시연한다.

### HTTPS 주소로 공개할 때

1. 터널(예: Tailscale Funnel)이 `http://127.0.0.1:5185`를 가리키게 한다.
2. `.env`의 `PUBLIC_ORIGIN`에 그 주소를 넣고 `docker compose up -d`를 다시 실행한다. 터널이 `X-Forwarded-Proto: https`를 보내 주면 없어도 되지만, 안 보내면 화면은 열리는데 로그인이 403으로 실패한다.
3. 주소를 연 동안에는 누구나 가입할 수 있다. 필요한 시간에만 연다.

## 운영

| 할 일 | 명령 |
|---|---|
| 상태 | `docker compose ps` |
| 로그 | `docker compose logs -f backend` |
| 메모리 | `docker stats --no-stream` |
| 멈추기(데이터 유지) | `docker compose down` |

**`docker compose down -v`는 DB와 사진을 모두 지운다.**

### 백업

DB와 사진은 함께 백업한다.

```bash
docker compose exec -T db sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysqldump -uroot --single-transaction bilim' > bilim-$(date +%y%m%d).sql
```

```bash
docker compose exec -T backend tar -C /app/uploads -cf - . > uploads-$(date +%y%m%d).tar
```

되살릴 때는 파일 이름을 바꿔 실행한다. 지금 있는 DB 내용은 백업 시점으로 바뀐다.

```bash
docker compose exec -T db sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot bilim' < bilim-날짜.sql
```

```bash
docker compose exec -T backend tar -C /app/uploads -xf - < uploads-날짜.tar
```

### 스키마가 바뀌었을 때

이미 데이터가 있는 DB에는 `schema.sql`이 다시 적용되지 않는다. 먼저 백업하고 바뀐 부분의 SQL을 직접 실행한다. 지워도 되는 시연 데이터뿐이라면 `docker compose down -v` 뒤 다시 띄운다.

첫 실행이 스키마 적용 중에 실패했을 때도 볼륨이 반쯤 만들어진 채 남으므로 같은 방법으로 처음부터 다시 만든다.

### 환경변수나 파일 저장을 추가할 때

- 사진은 `UPLOAD_DIR`(`/app/uploads`)에 저장해야 재배포 뒤에도 남는다.
- 사진을 내려 주는 주소는 `/api/` 아래에 둔다. 다른 주소는 nginx가 화면(index.html)으로 응답한다.
- 환경변수는 `.env`에 적는 것만으로는 컨테이너에 전달되지 않는다. `compose.yaml`의 `backend.environment`와 `.env.example`에도 추가한다.
