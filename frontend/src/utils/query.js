// 빈 조건은 주소에서 뺀다. { keyword: '', page: 2 } → { page: 2 }
export function compactQuery(query) {
  return Object.fromEntries(Object.entries(query).filter(([, value]) => value))
}

// 주소의 page 값은 누구나 고칠 수 있으므로 1 이상의 정수가 아니면 1로 본다.
export function toPageNumber(value) {
  return Math.max(1, Number.parseInt(value) || 1)
}

// 허용한 값이 아니면 기본값으로 바꾼다.
export function oneOf(value, allowed, fallback = '') {
  return allowed.includes(value) ? value : fallback
}
