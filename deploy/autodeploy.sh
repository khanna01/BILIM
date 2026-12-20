#!/usr/bin/env bash
# 홈서버 자동 배포. cron이 3분마다 실행한다. 설치와 끄는 법은 docs/deploy/README.md
#
# main에서 CI가 성공한 가장 새 커밋의 이미지를 받아 backend와 web만 바꾼다.
# db, tunnel, 볼륨은 건드리지 않고 .env에서는 IMAGE_TAG 한 줄만 고친다.
set -euo pipefail
umask 077
cd "$(dirname "$0")"

repo=khanna01/BILIM
registry=${REGISTRY:-ghcr.io/khanna01}
state=autodeploy
mkdir -p "$state"

# 앞선 실행이 끝나지 않았거나 사람이 꺼 두었으면 아무것도 하지 않는다.
exec 9> "$state/lock"
flock -n 9 || exit 0
[ ! -e "$state/off" ] || exit 0

# 같은 말이 3분마다 쌓이지 않게 달라졌을 때만 남긴다.
log() {
  [ "$1" != "$(cat "$state/last" 2> /dev/null)" ] || return 0
  echo "$1" > "$state/last"
  echo "$(date '+%F %T') $1" >> "$state/log"
}
stop() { log "$1"; exit 0; }
fetch() { curl -fsSL --max-time 30 "$1"; }

# 1. 올릴 커밋 찾기
current=$(sed -n 's/^IMAGE_TAG=//p' .env)
sha=$(fetch "https://api.github.com/repos/$repo/actions/workflows/ci.yml/runs?branch=main&event=push&status=success&per_page=1" \
  | jq -r '.workflow_runs[0].head_sha // empty') || stop "확인 실패: GitHub에서 CI 결과를 읽지 못함"
[[ $sha =~ ^[0-9a-f]{40}$ ]] || exit 0
tag=${sha:0:7}
[[ -z $current || $sha != "$current"* ]] || exit 0
! grep -qxs "$tag" "$state/failed" || exit 0

# 2. 자동으로 올려도 되는지 확인
running=$(docker compose ps --status running --services)
for service in db backend web; do
  grep -qx "$service" <<< "$running" || stop "멈춤: $service 가 꺼져 있음. 켜지면 다시 확인함"
done

# 사람이 고쳐야 하는 파일이다. 서버의 파일을 새 버전으로 바꾸면 다음 확인 때 배포된다.
for file in compose.yaml docs/database/schema.sql docs/database/spring-batch-mysql.sql; do
  fetch "https://raw.githubusercontent.com/$repo/$sha/$file" > "$state/new" || stop "확인 실패: $tag 의 $file 을 받지 못함"
  cmp -s "$state/new" "$file" || stop "멈춤: $tag 에서 $file 이 바뀜. 사람이 적용해야 함"
done

# 지금 버전보다 뒤의 커밋일 때만 올린다. 예전 버전으로 돌아가지 않는다.
relation=$(fetch "https://api.github.com/repos/$repo/compare/$current...$sha" | jq -r .status) \
  || stop "확인 실패: 지금 버전 '$current' 과 $tag 를 비교하지 못함"
[ "$relation" = ahead ] || stop "멈춤: $tag 가 지금 버전 $current 보다 새 커밋이 아님"

# 3. 이미지 받기
for name in bilim-backend bilim-web; do
  docker pull -q "$registry/$name:$sha" >> "$state/log" 2>&1 || stop "확인 실패: $tag 의 $name 이미지를 받지 못함"
  docker tag "$registry/$name:$sha" "$name:$tag"
done

# 4. 바꾸고 확인하기. .env는 성공한 뒤에 고치므로 항상 마지막으로 성공한 버전을 가리킨다.
up() { docker compose up -d --no-build --no-deps --wait --wait-timeout 300 backend web >> "$state/log" 2>&1; }
# 화면을 거쳐 API까지 닿는지 본다. 로그인 없이 부르므로 401이 정상이다.
answers() {
  local code
  code=$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "http://$(docker compose port web 80)/api/v1/items")
  [[ $code == 200 || $code == 401 ]]
}

log "배포 시작: $current → $tag"
if IMAGE_TAG=$tag up && answers; then
  sed -i "s/^IMAGE_TAG=.*/IMAGE_TAG=$tag/" .env
  log "배포 완료: $tag"
  exit 0
fi

docker compose logs --no-color --tail 80 backend web >> "$state/log" 2>&1 || true
echo "$tag" >> "$state/failed"
if up && answers; then
  log "배포 실패: $tag 가 정상이 되지 않아 $current 로 되돌림"
else
  log "배포 실패: $tag 도 안 되고 $current 로 되돌리지도 못함. 사람이 확인해야 함"
fi
exit 1
