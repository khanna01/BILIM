// 판정 로직 테스트 — 실행: node --test .github/scripts/notion-wbs-sync.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  parseWbs,
  linkedIssueNumbers,
  computeStatus,
  decideStatus,
  latestSprint,
  issueLink,
  planSync,
} from './notion-wbs-sync.mjs';

test('parseWbs: 본문 한 줄과 이슈 폼 칸을 읽는다', () => {
  assert.deepEqual(parseWbs('### 개요\n\n물품\n\nWBS: 3.1\n'), { id: '3.1', warning: null });
  assert.equal(parseWbs('- WBS: 2.3').id, '2.3');
  assert.equal(parseWbs('**WBS**: 4.2').id, '4.2');
  assert.equal(parseWbs('### WBS\n\n5.1\n\n### 할 일').id, '5.1');
  assert.deepEqual(parseWbs('WBS: 3.1 (PR 3개로 나눔)'), { id: '3.1', warning: null });
});

test('parseWbs: 본문 중간 언급·주석·빈 폼 칸은 연결로 보지 않는다', () => {
  assert.equal(parseWbs('대여·반납(WBS 4.x)이 물품 데이터를 쓴다'), null);
  assert.equal(parseWbs('<!-- WBS: 9.9 -->'), null);
  assert.equal(parseWbs('### WBS\n\n_No response_'), null);
  assert.equal(parseWbs(null), null);
});

test('parseWbs: 상위 행은 거르고, 여러 행은 첫 번째만 + 경고', () => {
  const parent = parseWbs('WBS: 2');
  assert.equal(parent.id, null);
  assert.match(parent.warning, /상위 행/);
  const multi = parseWbs('WBS: 3.1, 3.2');
  assert.equal(multi.id, '3.1');
  assert.match(multi.warning, /여러 개/);
});

test('linkedIssueNumbers: 제목 (#n)과 본문 키워드만 읽고 템플릿 주석은 무시한다', () => {
  const pr = {
    title: 'feat(item): 물품 등록 (#7)',
    body: '<!-- 이슈를 완전히 해결하면 Closes #12 -->\n- 관련 이슈: Refs #7, Closes #8\n#3과 충돌 주의',
  };
  assert.deepEqual([...linkedIssueNumbers(pr)].sort(), [7, 8]);
});

test('computeStatus: 규칙표', () => {
  const open = { state: 'open', hasPr: false };
  const openPr = { state: 'open', hasPr: true };
  const done = { state: 'closed', stateReason: 'completed' };
  const doneOld = { state: 'closed', stateReason: null };
  const dropped = { state: 'closed', stateReason: 'not_planned' };
  assert.equal(computeStatus([]), null);
  assert.equal(computeStatus([done, doneOld]), '완료');
  assert.equal(computeStatus([done, dropped]), '완료');
  assert.equal(computeStatus([dropped]), '취소');
  assert.equal(computeStatus([open, done]), '진행 중');
  assert.equal(computeStatus([open, openPr]), '진행 중');
  assert.equal(computeStatus([open]), '대기 중');
  assert.equal(computeStatus([open, dropped]), '대기 중');
});

test('decideStatus: 보류 유지·역행 금지·완료는 덮어씀', () => {
  assert.equal(decideStatus('보류', '진행 중'), '보류');
  assert.equal(decideStatus('보류', '완료'), '완료');
  assert.equal(decideStatus('진행 중', '대기 중'), '진행 중');
  assert.equal(decideStatus('완료', '진행 중'), '진행 중'); // 이슈 재오픈
  assert.equal(decideStatus('대기 중', null), '대기 중');
});

test('latestSprint: 가장 늦은 마일스톤, 모르는 제목은 무시', () => {
  assert.equal(latestSprint(['S1', 'S2']), 'S2');
  assert.equal(latestSprint(['기타']), null);
  assert.equal(latestSprint([]), null);
});

test('issueLink: 열린 이슈 중 가장 작은 번호, 모두 닫혔으면 마지막 이슈', () => {
  const i = (number, state) => ({ number, state, url: `u${number}` });
  assert.equal(issueLink([i(3, 'open'), i(1, 'closed'), i(2, 'open')]), 'u2');
  assert.equal(issueLink([i(1, 'closed'), i(5, 'closed')]), 'u5');
  assert.equal(issueLink([]), null);
});

test('planSync: 연결된 행만, 바뀐 칸만, 외부인·중복 이슈는 제외', () => {
  const C = 'COLLABORATOR';
  const rows = [
    { pageId: 'p2', id: '2', title: '공통 기반', status: '진행 중', sprint: null, issueUrl: null },
    { pageId: 'p23', id: '2.3', title: '인증', status: '진행 중', sprint: 'S2', issueUrl: null },
    { pageId: 'p31', id: '3.1', title: '물품', status: '대기 중', sprint: 'S1', issueUrl: null },
    { pageId: 'p32', id: '3.2', title: '사진', status: '대기 중', sprint: 'S2', issueUrl: null },
    { pageId: 'p33', id: '3.3', title: 'AI', status: '대기 중', sprint: 'S2', issueUrl: null },
  ];
  const issues = [
    { number: 1, url: 'i1', state: 'closed', stateReason: 'completed', milestone: 'S1', body: 'WBS: 2.3', authorAssociation: C },
    { number: 2, url: 'i2', state: 'open', milestone: 'S2', body: 'WBS: 2.3', authorAssociation: 'OWNER' },
    { number: 7, url: 'i7', state: 'open', milestone: 'S2', body: '### WBS\n\n3.1', authorAssociation: C },
    { number: 9, url: 'i9', state: 'open', milestone: null, body: 'WBS: 8.8', authorAssociation: C },
    { number: 10, url: 'i10', state: 'open', milestone: 'S3', body: 'WBS: 3.2', authorAssociation: 'NONE' },
    { number: 11, url: 'i11', state: 'closed', stateReason: 'duplicate', body: 'WBS: 3.3', authorAssociation: C },
    { number: 12, url: 'i12', state: 'open', milestone: 'S1', body: 'WBS: 2', authorAssociation: C },
  ];
  const prs = [
    { number: 20, state: 'closed', merged: true, title: 'feat (#7)', body: '', authorAssociation: C }, // 병합된 PR도 진행 근거
    { number: 21, state: 'open', merged: false, title: 'spam', body: 'Closes #2', authorAssociation: 'NONE' },
  ];
  const { changes, warnings } = planSync({ rows, issues, prs });

  assert.equal(warnings.length, 2); // 8.8 행 없음, #12 상위 행
  const byId = Object.fromEntries(changes.map((c) => [c.row.id, c.props]));
  // 2(상위)·3.2(외부인 이슈만)·3.3(중복 이슈만)은 그대로
  assert.deepEqual(Object.keys(byId).sort(), ['2.3', '3.1']);
  assert.deepEqual(byId['2.3'], { issueUrl: 'i2' });
  assert.deepEqual(byId['3.1'], { status: '진행 중', sprint: 'S2', issueUrl: 'i7' });
});
