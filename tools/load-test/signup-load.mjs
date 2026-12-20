// 여러 명이 한꺼번에 가입 → 로그인 → 물품 목록을 부를 때의 응답 시간을 잰다.
// 사용법과 결과: docs/test/SIGNUP_LOAD.md
//   node tools/load-test/signup-load.mjs --users 100 --rounds 3
import http from 'node:http'
import { setTimeout as sleep } from 'node:timers/promises'
import { pathToFileURL } from 'node:url'
import { parseArgs } from 'node:util'

const WAIT_LIMIT_MS = 60_000
// 화면(frontend/src/api/http.js)이 기다리는 시간. 넘으면 폰에는 실패로 보이지만 서버에서는 처리가 끝날 수 있다.
const SCREEN_LIMIT_MS = 10_000
const WATCH_INTERVAL_MS = 100
const PASSWORD = 'load-test-only-1'

// 한 단계는 요청을 만드는 법(request), 성공 코드(expect), 응답에서 챙길 값(done)이다.
// 시각 오픈 신청은 이 배열 끝에 한 항목을 더하면 된다. 앞 단계에서 실패한 사람은 다음 단계에 나오지 않는다.
const SIGNUP = {
  name: '가입',
  expect: 201,
  request: (user) => ({
    method: 'POST',
    path: '/api/v1/members',
    body: { name: '부하시험', email: user.email, password: PASSWORD },
  }),
}
const LOGIN = {
  name: '로그인',
  expect: 200,
  request: (user) => ({
    method: 'POST',
    path: '/api/v1/auth/login',
    body: { email: user.email, password: PASSWORD },
  }),
  done: (user, body) => {
    user.token = body.accessToken
  },
}
const ITEMS = {
  name: '물품 목록',
  expect: 200,
  request: (user) => ({ method: 'GET', path: '/api/v1/items?size=12', token: user.token }),
}
const STAGES = [SIGNUP, LOGIN, ITEMS]

// 공개 사이트나 홈서버에 부하를 주지 않게, 이 컴퓨터가 아니면 거절한다. 우회 옵션은 일부러 두지 않았다.
export function checkTarget(text) {
  const url = new URL(text)
  if (url.protocol !== 'http:' || !['localhost', '127.0.0.1', '[::1]'].includes(url.hostname)) {
    throw new Error(`이 컴퓨터의 http 주소에서만 실행합니다: ${url.origin}`)
  }
  // 배포 구성(compose.yaml)의 기본 포트다. 홈서버 안에서는 localhost:5185가 실제 공개 사이트다.
  if (url.port === '5185') {
    throw new Error('5185는 배포된 사이트의 포트라 실행하지 않습니다. 시험용은 다른 포트로 띄우세요.')
  }
  return url
}

// 정렬한 값에서 p% 위치의 값(가장 가까운 순위). 예: 100개의 95%는 95번째로 작은 값.
export function percentile(sorted, p) {
  return sorted[Math.max(0, Math.ceil((sorted.length * p) / 100) - 1)]
}

export function summarize(results) {
  const times = results.map((result) => result.ms).sort((a, b) => a - b)
  const codes = {}
  for (const { code } of results) codes[code] = (codes[code] ?? 0) + 1
  return {
    count: results.length,
    failed: results.filter((result) => !result.ok).length,
    median: percentile(times, 50),
    p95: percentile(times, 95),
    max: times.at(-1),
    late: times.filter((ms) => ms > SCREEN_LIMIT_MS).length,
    codes,
  }
}

// 실패해도 예외를 던지지 않고 code에 상태 코드나 연결 오류 이름을 담는다.
function send(target, agent, { method, path, body, token }, expect) {
  const started = performance.now()
  return new Promise((resolve) => {
    const finish = (code, text = '') => {
      const ms = performance.now() - started
      let parsed = null
      try {
        parsed = JSON.parse(text)
      } catch {
        // 연결 오류이거나 JSON이 아닌 응답이다.
      }
      const notJson = code === expect && parsed === null
      resolve({ ok: code === expect && !notJson, code: notJson ? `${code}(JSON 아님)` : code, ms, body: parsed })
    }
    const payload = body && JSON.stringify(body)
    const fail = (error) => finish(error.name === 'AbortError' ? '60초 초과' : (error.code ?? error.name))
    const request = http.request(new URL(path, target), {
      method,
      agent,
      signal: AbortSignal.timeout(WAIT_LIMIT_MS),
      headers: {
        ...(payload && { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(payload) }),
        ...(token && { Authorization: `Bearer ${token}` }),
      },
    })
    request.on('response', (response) => {
      const chunks = []
      response.on('data', (chunk) => chunks.push(chunk))
      response.on('end', () => finish(response.statusCode, Buffer.concat(chunks).toString('utf8')))
      response.on('error', fail)
    })
    request.on('error', fail)
    request.end(payload)
  })
}

// 폰마다 연결이 따로이므로 사람마다 연결을 하나씩 둔다.
const newUser = (email) => ({ email, agent: new http.Agent({ keepAlive: true, maxSockets: 1 }) })

async function act(target, user, stage) {
  const result = await send(target, user.agent, stage.request(user), stage.expect)
  if (result.ok) stage.done?.(user, result.body)
  return result
}

// 이미 로그인한 사람 한 명이 단계가 끝날 때까지 물품 목록을 계속 본다.
async function watch(target, watcher, isOver) {
  const results = []
  while (!isOver()) {
    results.push(await act(target, watcher, ITEMS))
    await sleep(WATCH_INTERVAL_MS)
  }
  return results
}

async function runRound(target, count, spreadMs, prefix) {
  const watcher = newUser(`${prefix}-watch@example.invalid`)
  for (const stage of [SIGNUP, LOGIN]) {
    const result = await act(target, watcher, stage)
    if (!result.ok) {
      throw new Error(`시험을 시작하지 못했습니다(${stage.name}: ${result.code}). 서버 주소와 DB를 확인하세요.`)
    }
  }

  let users = Array.from({ length: count }, (_, i) => newUser(`${prefix}-${i + 1}@example.invalid`))
  const everyone = [watcher, ...users]
  const rows = []
  for (const stage of STAGES) {
    let over = false
    const watching = watch(target, watcher, () => over)
    const started = performance.now()
    const results = await Promise.all(
      users.map(async (user, i) => {
        if (spreadMs) await sleep((spreadMs * i) / users.length)
        return act(target, user, stage)
      }),
    )
    const elapsed = performance.now() - started
    over = true
    rows.push({ stage: stage.name, ...summarize(results), elapsed, watch: summarize(await watching) })
    users = users.filter((_, i) => results[i].ok)
    if (users.length === 0) break
  }
  for (const user of everyone) user.agent.destroy()
  return rows
}

const ms = (value) => Math.round(value).toLocaleString('en-US')
const codeText = (codes) =>
  Object.entries(codes)
    .map(([code, n]) => `${code}×${n}`)
    .join(' ')

function print(rows) {
  console.log('| 단계 | 요청 | 실패 | 중간값 | 95% | 최댓값 | 10초 초과 | 모두 끝남 | 결과 코드 | 보던 사람: 중간값 / 최댓값 / 실패 |')
  console.log('|---|---|---|---|---|---|---|---|---|---|')
  for (const row of rows) {
    const cells = [
      row.stage, row.count, row.failed, ms(row.median), ms(row.p95), ms(row.max), row.late, ms(row.elapsed),
      codeText(row.codes), `${ms(row.watch.median)} / ${ms(row.watch.max)} / ${row.watch.failed}`,
    ]
    console.log(`| ${cells.join(' | ')} |`)
  }
}

async function main() {
  const { values } = parseArgs({
    options: {
      target: { type: 'string', default: 'http://127.0.0.1:8080' },
      users: { type: 'string', default: '100' },
      rounds: { type: 'string', default: '1' },
      spread: { type: 'string', default: '0' },
    },
  })
  const target = checkTarget(values.target)
  const [users, rounds, spread] = [values.users, values.rounds, values.spread].map(Number)
  if (!Number.isInteger(users) || users < 1 || users > 500) throw new Error('--users는 1~500 사이의 정수입니다.')
  if (!Number.isInteger(rounds) || rounds < 1) throw new Error('--rounds는 1 이상의 정수입니다.')
  if (!(spread >= 0 && spread <= 600)) throw new Error('--spread는 0~600 사이의 초입니다.')

  const run = `load-${Date.now().toString(36)}`
  console.log(`대상 ${target.origin}, ${users}명, ${spread ? `${spread}초에 나눠 출발` : '동시에 출발'}. 시간 단위는 ms`)
  let problems = 0
  try {
    for (let round = 1; round <= rounds; round++) {
      console.log(`\n${round}회차\n`)
      const rows = await runRound(target, users, spread * 1000, `${run}-${round}`)
      print(rows)
      problems += rows.reduce((sum, row) => sum + row.failed + row.late + row.watch.failed + row.watch.late, 0)
    }
  } finally {
    console.log(`
이번에 만든 계정을 지우는 SQL(시험용 DB에서만):
DELETE FROM refresh_sessions WHERE member_id IN (SELECT id FROM members WHERE email LIKE '${run}-%@example.invalid');
DELETE FROM members WHERE email LIKE '${run}-%@example.invalid';`)
  }
  // 실패나 10초 초과가 하나라도 있으면 1로 끝난다. 인원을 늘려 가며 돌릴 때 여기서 멈추게 한다.
  if (problems) process.exitCode = 1
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  main().catch((error) => {
    console.error(error.message)
    process.exitCode = 1
  })
}
