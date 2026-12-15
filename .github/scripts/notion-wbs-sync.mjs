// GitHub 이슈·PR 상태를 읽어 노션 📊 WBS DB의 「이슈」「상태」「스프린트」 칸을 맞춘다.
//
// 연결: 이슈 본문에 `WBS: 3.1` 한 줄(또는 이슈 폼의 「WBS」 칸)이 있으면 그 이슈는 WBS 3.1 행 소속이다.
//       한 행에 이슈 여러 개 가능, 한 이슈는 한 행. 레포 소유자·협업자가 쓴 이슈·PR만 센다.
// 상태: 연결 이슈 모두 완료로 닫힘 → 완료 / 모두 not planned → 취소
//       열린 이슈가 있고 (이슈를 가리키는 열린·병합된 PR 또는 완료된 이슈가 있음) → 진행 중 / 그 외 → 대기 중
//       노션이 「보류」면 완료·취소일 때만 덮어쓰고, 「진행 중」을 「대기 중」으로 되돌리지 않는다.
// 스프린트: 연결 이슈 마일스톤 중 가장 늦은 것.  이슈 칸: 지금 열린 이슈 중 번호가 가장 작은 것.
// 기간·담당·작업명·요구사항 ID와 상위 행(점 없는 ID)은 건드리지 않는다.
// 노션만 고쳤을 때(행 추가·ID 변경)는 이벤트가 없으므로 Actions 탭에서 수동 실행한다.
//
// 환경변수
//   GITHUB_TOKEN   이슈·PR 읽기용 (Actions에서는 github.token, 로컬은 `gh auth token`)
//   NOTION_TOKEN   노션 connection 토큰 (없으면 아무것도 하지 않고 끝낸다 — 포크 PR 등)
//   DRY_RUN        "true"면 노션에 쓰지 않고 바뀔 내용만 출력한다
//   NOTION_FIXTURE 로컬 검증용: 노션 대신 읽을 WBS 행 JSON 파일 경로 (항상 dry-run으로 동작)
//
// 외부 패키지 없이 Node 18+ 내장 fetch만 쓴다.

import { readFileSync, appendFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

const NOTION_VERSION = '2026-03-11';
const DEFAULT_DATA_SOURCE_ID = '430157a5-7f6f-813b-91f3-000b9cb4a51f'; // 📊 WBS
const SPRINT_ORDER = ['S0', 'S1', 'S2', 'S3', '발표']; // 노션 「스프린트」 선택지 순서

// 노션 칸 이름 — DB에서 칸 이름을 바꾸면 여기도 바꾼다.
const PROP = { id: 'ID', title: '작업', status: '상태', sprint: '스프린트', issue: '이슈' };

// ───────────────────────── 판정 로직 (순수 함수 — 테스트 대상) ─────────────────────────

/** HTML 주석(<!-- -->)을 지운다. PR 템플릿 안내문의 `Closes #12` 같은 예시를 실제 연결로 읽지 않기 위해서. */
export function stripComments(text) {
  return (text ?? '').replace(/<!--[\s\S]*?-->/g, '');
}

/**
 * 이슈 본문에서 WBS 표시를 찾는다. 없으면 null, 있으면 { id, warning }.
 * 잡는 예:   `WBS: 3.1` (줄 맨 앞, 앞에 `- `·`**` 허용) / 이슈 폼이 만든 `### WBS` 바로 아래 줄의 `3.1`
 * 안 잡는 예: 본문 중간의 「대여·반납(WBS 4.x)」 같은 언급, HTML 주석 안, 빈 폼 칸(`_No response_`)
 * 걸러 내는 예: `WBS: 2`(상위 행 — 자동으로 고치지 않음), `WBS: 3.1, 3.2`(한 이슈 = 한 행만 지원)
 */
export function parseWbs(body) {
  const text = stripComments(body);
  const m =
    text.match(/^[ \t]*(?:[-*][ \t]+)?\**WBS\**[ \t]*[:：][ \t]*([^\n]*)/im) ??
    text.match(/^###[ \t]*WBS[^\n]*\n\s*([^\n]*)/im);
  if (!m) return null;
  // 줄 맨 앞의 ID 목록만 본다 — `3.1 (PR 3개로 나눔)`의 3은 ID가 아니다.
  const lead = m[1].match(/^\s*(\d+(?:\.\d+)*(?:\s*[,，/·]\s*\d+(?:\.\d+)*)*)/);
  if (!lead) return null; // `_No response_` 등
  const ids = lead[1].split(/\s*[,，/·]\s*/);
  const id = ids[0];
  if (!id.includes('.')) return { id: null, warning: `상위 행 ${id}은 자동으로 고치지 않습니다 — x.y 형식으로 적어 주세요` };
  if (ids.length > 1) return { id, warning: `WBS를 여러 개 적었습니다(${ids.join(', ')}) — 첫 번째 ${id}만 연결합니다` };
  return { id, warning: null };
}

/**
 * PR 제목·본문에서 이 PR이 다루는 이슈 번호를 모은다.
 * 잡는 예:   제목 끝 `(#7)` — 팀 PR 제목 규칙 / 본문 `Closes #7`·`Fixes #7`·`Resolves #7`·`Refs #7`
 * 안 잡는 예: PR 템플릿 주석 안의 `Closes #12` 예시, 「#3과 충돌 주의」 같은 언급
 */
export function linkedIssueNumbers(pr) {
  const nums = new Set();
  for (const m of (pr.title ?? '').matchAll(/\(#(\d+)\)/g)) nums.add(Number(m[1]));
  const body = stripComments(pr.body);
  for (const m of body.matchAll(/\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?|refs?)\b[ \t:]*#(\d+)/gi)) {
    nums.add(Number(m[1]));
  }
  return nums;
}

/** 닫힌 이슈가 「일을 끝내서」 닫혔는가. 사유가 비어 있는 옛 이슈도 완료로 본다. */
const isDone = (i) => i.state === 'closed' && (i.stateReason === 'completed' || i.stateReason == null);

/**
 * 한 WBS 행에 연결된 이슈들로 상태를 계산한다. (duplicate로 닫힌 이슈는 미리 빠져 있다)
 * issues: [{ state: 'open'|'closed', stateReason, hasPr }]  — hasPr: 이 이슈를 가리키는 열린 PR 또는 병합된 PR이 있음
 */
export function computeStatus(issues) {
  if (issues.length === 0) return null;
  const open = issues.filter((i) => i.state === 'open');
  const done = issues.filter(isDone);
  if (open.length === 0) return done.length > 0 ? '완료' : '취소';
  if (done.length > 0 || open.some((i) => i.hasPr)) return '진행 중';
  return '대기 중';
}

/** 계산값과 노션 현재값을 견줘 최종 상태를 정한다 (사람이 정한 값 보호). */
export function decideStatus(current, computed) {
  if (!computed) return current;
  if (computed === '완료' || computed === '취소') return computed;
  if (current === '보류') return current; // 보류는 사람의 판단
  if (current === '진행 중' && computed === '대기 중') return current; // 역행하지 않음
  return computed;
}

/** 마일스톤 제목들 중 가장 늦은 스프린트. 노션 선택지에 없는 제목은 무시한다. */
export function latestSprint(milestones) {
  let best = -1;
  for (const m of milestones) {
    const idx = SPRINT_ORDER.indexOf(m);
    if (idx > best) best = idx;
  }
  return best >= 0 ? SPRINT_ORDER[best] : null;
}

/**
 * 「이슈」 칸에 넣을 링크 하나 (칸이 url 1개짜리라서).
 * 지금 손대고 있는 이슈 = 열린 이슈 중 번호가 가장 작은 것. 모두 닫혔으면 마지막(번호가 가장 큰) 이슈.
 * (검색 링크 `"WBS 2.3"`은 본문 속 「WBS 3.2」 언급까지 잡아 쓰지 않는다 — 리뷰 실측)
 */
export function issueLink(issues) {
  if (issues.length === 0) return null;
  const sorted = [...issues].sort((a, b) => a.number - b.number);
  const open = sorted.find((i) => i.state === 'open');
  return (open ?? sorted[sorted.length - 1]).url;
}

// 레포 사람(소유자·협업자)이 쓴 이슈·PR만 센다 — 공개 레포라 외부인이 `WBS: 3.1` 이슈를 열어 노션을 움직이지 못하게.
const TRUSTED = new Set(['OWNER', 'MEMBER', 'COLLABORATOR']);
export const isTrusted = (item) => TRUSTED.has(item.authorAssociation);

/**
 * 동기화 계획을 세운다.
 * rows:   [{ pageId, id, title, status, sprint, issueUrl }]  — 노션 WBS 행
 * issues: [{ number, url, state, stateReason, milestone, body, authorAssociation }] — PR 제외
 * prs:    [{ number, state, merged, title, body, authorAssociation }]
 * 반환: { changes: [{ row, props: {status?, sprint?, issueUrl?}, issues }], warnings: [] }
 */
export function planSync({ rows, issues, prs }) {
  const warnings = [];
  const prIssues = new Set(); // 열린 PR이나 병합된 PR이 가리키는 이슈
  for (const pr of prs) {
    if (!isTrusted(pr)) continue;
    if (pr.state !== 'open' && !pr.merged) continue;
    for (const n of linkedIssueNumbers(pr)) prIssues.add(n);
  }

  const byWbs = new Map();
  for (const issue of issues) {
    if (!isTrusted(issue)) continue;
    if (issue.stateReason === 'duplicate') continue; // 중복으로 닫힌 이슈는 일의 단위가 아니다
    const wbs = parseWbs(issue.body);
    if (!wbs) continue;
    if (wbs.warning) warnings.push(`#${issue.number}: ${wbs.warning}`);
    if (!wbs.id) continue;
    if (!byWbs.has(wbs.id)) byWbs.set(wbs.id, []);
    byWbs.get(wbs.id).push({ ...issue, hasPr: prIssues.has(issue.number) });
  }

  const rowById = new Map(rows.map((r) => [r.id, r]));
  for (const [wbs, list] of byWbs) {
    if (!rowById.has(wbs)) {
      warnings.push(`WBS ${wbs} 행이 노션에 없습니다 (이슈 ${list.map((i) => '#' + i.number).join(', ')})`);
    }
  }

  const changes = [];
  for (const row of rows) {
    const list = byWbs.get(row.id);
    if (!list || list.length === 0) continue;
    list.sort((a, b) => a.number - b.number);

    const props = {};
    const status = decideStatus(row.status, computeStatus(list));
    if (status && status !== row.status) props.status = status;

    const sprint = latestSprint(list.map((i) => i.milestone).filter(Boolean));
    if (sprint && sprint !== row.sprint) props.sprint = sprint;

    const link = issueLink(list);
    if (link && link !== row.issueUrl) props.issueUrl = link;

    if (Object.keys(props).length > 0) {
      changes.push({ row, props, issues: list.map((i) => i.number) });
    }
  }
  return { changes, warnings };
}

// ───────────────────────── GitHub 읽기 ─────────────────────────

async function githubAll(repo, token) {
  const headers = { Accept: 'application/vnd.github+json', 'X-GitHub-Api-Version': '2022-11-28' };
  if (token) headers.Authorization = `Bearer ${token}`;
  const items = [];
  for (let page = 1; page <= 20; page++) {
    const res = await fetch(`https://api.github.com/repos/${repo}/issues?state=all&per_page=100&page=${page}`, { headers });
    if (!res.ok) throw new Error(`GitHub API ${res.status}: ${await res.text()}`);
    const batch = await res.json();
    items.push(...batch);
    if (batch.length < 100) break;
  }
  // /issues는 PR도 함께 돌려준다 — pull_request 키로 구분한다.
  const issues = items
    .filter((i) => !i.pull_request)
    .map((i) => ({
      number: i.number,
      url: i.html_url,
      state: i.state,
      stateReason: i.state_reason,
      milestone: i.milestone?.title ?? null,
      body: i.body ?? '',
      authorAssociation: i.author_association,
    }));
  const prs = items
    .filter((i) => i.pull_request)
    .map((i) => ({
      number: i.number,
      state: i.state,
      merged: Boolean(i.pull_request.merged_at),
      title: i.title,
      body: i.body ?? '',
      authorAssociation: i.author_association,
    }));
  return { issues, prs };
}

// ───────────────────────── 노션 읽기·쓰기 ─────────────────────────

async function notionFetch(path, token, init = {}) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const res = await fetch(`https://api.notion.com/v1${path}`, {
      ...init,
      headers: {
        Authorization: `Bearer ${token}`,
        'Notion-Version': NOTION_VERSION,
        'Content-Type': 'application/json',
      },
    });
    if (res.status === 429 || res.status === 529) {
      const wait = Number(res.headers.get('retry-after') ?? 1);
      await new Promise((r) => setTimeout(r, wait * 1000));
      continue;
    }
    if (!res.ok) throw new Error(`Notion API ${res.status}: ${await res.text()}`);
    return res.json();
  }
  throw new Error('Notion API: 재시도 횟수 초과 (rate limit)');
}

const plain = (rich) => (rich ?? []).map((t) => t.plain_text).join('').trim();

function toRow(page) {
  const p = page.properties;
  return {
    pageId: page.id,
    id: plain(p[PROP.id]?.rich_text),
    title: plain(p[PROP.title]?.title),
    status: p[PROP.status]?.status?.name ?? null,
    sprint: p[PROP.sprint]?.select?.name ?? null,
    issueUrl: p[PROP.issue]?.url ?? null,
  };
}

async function notionRows(dataSourceId, token) {
  const rows = [];
  let cursor;
  do {
    const body = { page_size: 100, ...(cursor ? { start_cursor: cursor } : {}) };
    const res = await notionFetch(`/data_sources/${dataSourceId}/query`, token, {
      method: 'POST',
      body: JSON.stringify(body),
    });
    rows.push(...res.results.map(toRow));
    cursor = res.has_more ? res.next_cursor : undefined;
  } while (cursor);
  return rows.filter((r) => r.id);
}

function toNotionProps(props) {
  const out = {};
  if (props.status) out[PROP.status] = { status: { name: props.status } };
  if (props.sprint) out[PROP.sprint] = { select: { name: props.sprint } };
  if (props.issueUrl) out[PROP.issue] = { url: props.issueUrl };
  return out;
}

// ───────────────────────── 실행 ─────────────────────────

function describe(change) {
  const { row, props } = change;
  const parts = [];
  if (props.status) parts.push(`상태 ${row.status ?? '(없음)'} → ${props.status}`);
  if (props.sprint) parts.push(`스프린트 ${row.sprint ?? '(없음)'} → ${props.sprint}`);
  if (props.issueUrl) parts.push(`이슈 링크 ${row.issueUrl ? '교체' : '추가'}`);
  return `WBS ${row.id} ${row.title} [${change.issues.map((n) => '#' + n).join(', ')}]: ${parts.join(' · ')}`;
}

async function main() {
  const repo = process.env.GITHUB_REPOSITORY || 'khanna01/BILIM';
  const fixture = process.env.NOTION_FIXTURE;
  const notionToken = process.env.NOTION_TOKEN;
  const dryRun = process.env.DRY_RUN === 'true' || Boolean(fixture);
  const dataSourceId = process.env.NOTION_WBS_DATA_SOURCE_ID || DEFAULT_DATA_SOURCE_ID;

  if (!fixture && !notionToken) {
    console.log('NOTION_TOKEN이 없어 건너뜁니다 (포크 PR이거나 secret 미설정).');
    return;
  }

  const { issues, prs } = await githubAll(repo, process.env.GITHUB_TOKEN);
  const rows = fixture ? JSON.parse(readFileSync(fixture, 'utf8')) : await notionRows(dataSourceId, notionToken);
  const { changes, warnings } = planSync({ rows, issues, prs });

  const linked = issues.filter((i) => isTrusted(i) && parseWbs(i.body)?.id).length;
  // 사람이 꼭 눈으로 확인할 두 가지를 맨 위에 따로 보여 준다.
  // - 완료: 행의 일 중 이슈로 만들지 않은 부분이 남았는데 「완료」가 찍혔을 수 있다
  // - 스프린트 변경: 「기간」 칸은 자동으로 바꾸지 않으므로 Timeline 막대 위치를 사람이 맞춰야 한다
  const doneRows = changes.filter((c) => c.props.status === '완료').map((c) => `WBS ${c.row.id}`);
  const sprintRows = changes.filter((c) => c.props.sprint).map((c) => `WBS ${c.row.id}(${c.props.sprint})`);
  const lines = [
    `이슈 ${issues.length}개 중 WBS 연결 ${linked}개 · PR ${prs.length}개 · WBS 행 ${rows.length}개`,
    ...(doneRows.length ? [`확인: 완료로 바뀜 — ${doneRows.join(', ')} (행의 남은 일이 정말 없는지)`] : []),
    ...(sprintRows.length ? [`확인: 스프린트 바뀜 — ${sprintRows.join(', ')} (노션 「기간」 칸은 손으로 맞추기)`] : []),
    ...warnings.map((w) => `경고: ${w}`),
    changes.length === 0 ? '바뀔 칸이 없습니다.' : `바뀔 행 ${changes.length}개${dryRun ? ' (dry-run — 노션에 쓰지 않음)' : ''}`,
    ...changes.map((c) => `- ${describe(c)}`),
  ];
  console.log(lines.join('\n'));
  if (process.env.GITHUB_STEP_SUMMARY) {
    appendFileSync(process.env.GITHUB_STEP_SUMMARY, `### 노션 WBS 동기화\n\n${lines.join('\n')}\n`);
  }

  if (dryRun) return;
  for (const change of changes) {
    await notionFetch(`/pages/${change.row.pageId}`, notionToken, {
      method: 'PATCH',
      body: JSON.stringify({ properties: toNotionProps(change.props) }),
    });
    await new Promise((r) => setTimeout(r, 400)); // 노션 요청 한도(평균 초당 3회) 아래로
  }
  console.log(`노션 ${changes.length}개 행을 고쳤습니다.`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((err) => {
    console.error(err.message);
    process.exit(1);
  });
}
