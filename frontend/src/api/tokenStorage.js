// 로그인 토큰을 브라우저 localStorage에 보관한다.
// 토큰 두 개는 항상 함께 바뀌므로 한 키에 묶어 저장한다.
export const TOKEN_KEY = 'bilim.auth'

export function loadTokens() {
  try {
    const tokens = JSON.parse(localStorage.getItem(TOKEN_KEY))
    return tokens?.accessToken && tokens?.refreshToken ? tokens : null
  } catch {
    return null
  }
}

// email은 다른 탭에서 계정이 바뀌었는지 알아보는 데 쓴다.
export function saveTokens({ accessToken, refreshToken, email }) {
  localStorage.setItem(TOKEN_KEY, JSON.stringify({ accessToken, refreshToken, email }))
}

export function clearTokens() {
  localStorage.removeItem(TOKEN_KEY)
}
