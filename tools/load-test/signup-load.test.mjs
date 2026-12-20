// 실행: node --test tools/load-test/signup-load.test.mjs
import assert from 'node:assert/strict'
import test from 'node:test'
import { checkTarget, percentile, summarize } from './signup-load.mjs'

test('이 컴퓨터의 주소만 허용한다', () => {
  for (const target of ['http://localhost:8080', 'http://127.0.0.1:8094', 'http://[::1]:8080']) {
    assert.doesNotThrow(() => checkTarget(target))
  }
  for (const target of [
    'https://bilim.example.com',
    'http://localhost.example.com',
    'http://localhost@example.com',
    'http://192.168.0.10:8080',
    'http://0.0.0.0:8080',
    'https://localhost:8080',
  ]) {
    assert.throws(() => checkTarget(target), /이 컴퓨터의 http 주소/)
  }
  assert.throws(() => checkTarget('http://localhost:5185'), /5185/)
})

test('백분위는 가장 가까운 순위의 값이다', () => {
  const values = Array.from({ length: 100 }, (_, i) => i + 1)
  assert.deepEqual(
    [50, 95, 100].map((p) => percentile(values, p)),
    [50, 95, 100],
  )
  assert.equal(percentile([7], 95), 7)
})

test('실패, 10초 초과, 결과 코드를 센다', () => {
  const summary = summarize([
    { ok: true, code: 201, ms: 30 },
    { ok: false, code: 409, ms: 10 },
    { ok: true, code: 201, ms: 10_001 },
    { ok: false, code: 'ECONNRESET', ms: 20 },
  ])
  assert.deepEqual(summary, {
    count: 4,
    failed: 2,
    median: 20,
    p95: 10_001,
    max: 10_001,
    late: 1,
    codes: { 201: 2, 409: 1, ECONNRESET: 1 },
  })
})
